package com.fintech.marketplace.order;

import com.fintech.marketplace.common.DependencyRejectedException;
import com.fintech.marketplace.common.Timestamps;
import com.fintech.marketplace.seller.Seller;
import com.fintech.marketplace.seller.SellerService;
import com.fintech.marketplace.seller.SettlementAccounts;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
class OrderSaga {

    private static final Logger log = LoggerFactory.getLogger(OrderSaga.class);

    private final OrderRepository orders;
    private final OrderTransitions transitions;
    private final AcquiringClient acquiring;
    private final ProcessingClient processing;
    private final SellerService sellers;
    private final SettlementAccounts settlementAccounts;
    private final OrderSagaProperties properties;

    OrderSaga(OrderRepository orders, OrderTransitions transitions, AcquiringClient acquiring,
            ProcessingClient processing, SellerService sellers, SettlementAccounts settlementAccounts,
            OrderSagaProperties properties) {
        this.orders = orders;
        this.transitions = transitions;
        this.acquiring = acquiring;
        this.processing = processing;
        this.sellers = sellers;
        this.settlementAccounts = settlementAccounts;
        this.properties = properties;
    }

    void advance(UUID orderId) {
        Order order = load(orderId);
        while (order.status().isInProgress()) {
            try {
                if (!step(order)) {
                    retryLater(order, "The platform is still processing the request");
                    return;
                }
            } catch (StepRefusedException e) {
                park(order, e.getMessage());
                return;
            } catch (RuntimeException e) {
                retryLater(order, e.toString());
                return;
            }
            order = load(orderId);
        }
    }

    private boolean step(Order order) {
        return switch (order.status()) {
            case CHARGING_CARD -> chargeCard(order);
            case RECORDING_PAYMENT -> recordPayment(order);
            case REVERSING_CHARGE -> reverseCharge(order);
            case RETURNING_FUNDS -> returnFunds(order);
            case REFUNDING_CARD -> refundCard(order);
            case PAYING_OUT -> payOut(order);
            default -> throw new IllegalStateException("Order " + order.id() + " has nothing to do");
        };
    }

    private boolean chargeCard(Order order) {
        CardPayment charge;
        if (order.cardPaymentId() == null) {
            try {
                charge = acquiring.charge(order.stepKey("charge"), order);
            } catch (DependencyRejectedException e) {
                transitions.cardDeclined(order, null, "The card was not accepted");
                return true;
            }
        } else {
            charge = acquiring.get(order.cardPaymentId());
        }
        if (charge.captured()) {
            transitions.cardCharged(order, charge.id());
            return true;
        }
        if (charge.declined()) {
            transitions.cardDeclined(order, charge.id(), charge.declineReason());
            return true;
        }
        orders.saveCardPayment(order.id(), charge.id());
        return false;
    }

    private boolean recordPayment(Order order) {
        Payment payment;
        if (order.paymentId() == null) {
            UUID settlementAccount = settlementAccounts.forCurrency(order.currency());
            UUID escrowAccount = sellerOf(order).escrowAccountId();
            try {
                payment = processing.pay(order.stepKey("payment"), order.buyerId(), settlementAccount, escrowAccount,
                        order.amount(), order.currency());
            } catch (DependencyRejectedException e) {
                return refusePayment(order, e.getMessage());
            }
        } else {
            payment = processing.getPayment(order.paymentId());
        }
        if (payment.captured()) {
            transitions.paymentRecorded(order, payment.id());
            return true;
        }
        if (payment.refused()) {
            return refusePayment(order, payment.failureReason());
        }
        orders.savePayment(order.id(), payment.id());
        return false;
    }

    private boolean refusePayment(Order order, String reason) {
        log.error("Payment of order {} was refused, the card charge will be reversed: {}", order.id(), reason);
        transitions.paymentRefused(order);
        return true;
    }

    private boolean reverseCharge(Order order) {
        transitions.chargeReversed(order, refundToCard(order).id());
        return true;
    }

    private boolean returnFunds(Order order) {
        Refund refund = order.refundId() == null
                ? requireAccepted("refund", () -> processing.refund(order.stepKey("refund"), order.buyerId(),
                        order.paymentId(), order.amount()))
                : processing.getRefund(order.refundId());
        if (refund.completed()) {
            transitions.fundsReturned(order, refund.id());
            return true;
        }
        if (refund.refused()) {
            throw new StepRefusedException("Refund " + refund.id() + " failed: " + refund.failureReason());
        }
        orders.saveRefund(order.id(), refund.id());
        return false;
    }

    private boolean refundCard(Order order) {
        transitions.cardRefunded(order, refundToCard(order).id());
        return true;
    }

    private boolean payOut(Order order) {
        Seller seller = sellerOf(order);
        Payment payout = order.payoutId() == null
                ? requireAccepted("payout", () -> processing.pay(order.stepKey("payout"), order.buyerId(),
                        seller.escrowAccountId(), seller.payoutAccountId(), order.amount(), order.currency()))
                : processing.getPayment(order.payoutId());
        if (payout.captured()) {
            transitions.paidOut(order, payout.id());
            return true;
        }
        if (payout.refused()) {
            throw new StepRefusedException("Payout " + payout.id() + " failed: " + payout.failureReason());
        }
        orders.savePayout(order.id(), payout.id());
        return false;
    }

    private CardRefund refundToCard(Order order) {
        CardRefund refund = requireAccepted("card refund",
                () -> acquiring.refund(order.stepKey("card-refund"), order));
        if (!refund.completed()) {
            throw new StepRefusedException("Card refund " + refund.id() + " is " + refund.status());
        }
        return refund;
    }

    private static <T> T requireAccepted(String step, Supplier<T> call) {
        try {
            return call.get();
        } catch (DependencyRejectedException e) {
            throw new StepRefusedException("The " + step + " was refused: " + e.getMessage());
        }
    }

    private void retryLater(Order order, String error) {
        int attempts = order.attempts() + 1;
        if (attempts >= properties.maxAttempts()) {
            park(order, error);
            return;
        }
        log.warn("Order {} stays in {} after attempt {}: {}", order.id(), order.status(), attempts, error);
        orders.scheduleRetry(order, Timestamps.now().plus(properties.backoffAfter(attempts)), error);
    }

    private void park(Order order, String error) {
        log.error("Order {} in {} needs attention: {}", order.id(), order.status(), error);
        orders.parkForAttention(order, error);
    }

    private Seller sellerOf(Order order) {
        return sellers.get(order.sellerId());
    }

    private Order load(UUID id) {
        return orders.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
    }
}
