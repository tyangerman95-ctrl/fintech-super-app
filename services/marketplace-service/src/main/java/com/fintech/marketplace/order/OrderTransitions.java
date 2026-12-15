package com.fintech.marketplace.order;

import com.fintech.marketplace.common.Timestamps;
import com.fintech.marketplace.product.ProductService;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class OrderTransitions {

    private final OrderRepository orders;
    private final ProductService products;
    private final OrderNotifications notifications;
    private final OrderSagaProperties saga;

    OrderTransitions(OrderRepository orders, ProductService products, OrderNotifications notifications,
            OrderSagaProperties saga) {
        this.orders = orders;
        this.products = products;
        this.notifications = notifications;
        this.saga = saga;
    }

    @Transactional
    public void cardCharged(Order order, UUID cardPaymentId) {
        if (move(order, OrderStatus.RECORDING_PAYMENT)) {
            orders.saveCardPayment(order.id(), cardPaymentId);
        }
    }

    @Transactional
    public void cardDeclined(Order order, UUID cardPaymentId, String reason) {
        if (move(order, OrderStatus.FAILED)) {
            orders.saveCardPayment(order.id(), cardPaymentId);
            orders.saveFailureReason(order.id(), reason);
            returnToStock(order);
            notifications.failed(order);
        }
    }

    @Transactional
    public void paymentRecorded(Order order, UUID paymentId) {
        if (move(order, OrderStatus.PAID)) {
            orders.savePayment(order.id(), paymentId);
            notifications.paid(order);
        }
    }

    @Transactional
    public void paymentRefused(Order order) {
        if (move(order, OrderStatus.REVERSING_CHARGE)) {
            orders.saveFailureReason(order.id(), "The payment was not accepted, the money is returned to the card");
        }
    }

    @Transactional
    public boolean refundRequested(Order order) {
        return move(order, OrderStatus.PAID, OrderStatus.RETURNING_FUNDS);
    }

    @Transactional
    public boolean receiptConfirmed(Order order) {
        return move(order, OrderStatus.PAID, OrderStatus.PAYING_OUT);
    }

    @Transactional
    public void fundsReturned(Order order, UUID refundId) {
        if (move(order, OrderStatus.REFUNDING_CARD)) {
            orders.saveRefund(order.id(), refundId);
            returnToStock(order);
            notifications.cancelled(order);
        }
    }

    @Transactional
    public void cardRefunded(Order order, UUID cardRefundId) {
        if (move(order, OrderStatus.REFUNDED)) {
            orders.saveCardRefund(order.id(), cardRefundId);
            notifications.refunded(order);
        }
    }

    @Transactional
    public void chargeReversed(Order order, UUID cardRefundId) {
        if (move(order, OrderStatus.FAILED)) {
            orders.saveCardRefund(order.id(), cardRefundId);
            returnToStock(order);
            notifications.failed(order);
        }
    }

    @Transactional
    public void paidOut(Order order, UUID payoutId) {
        if (move(order, OrderStatus.COMPLETED)) {
            orders.savePayout(order.id(), payoutId);
            notifications.paidOut(order);
        }
    }

    private void returnToStock(Order order) {
        products.release(order.productId(), order.quantity());
    }

    private boolean move(Order order, OrderStatus to) {
        return move(order, order.status(), to);
    }

    private boolean move(Order order, OrderStatus from, OrderStatus to) {
        return orders.move(order.id(), from, to, to.isInProgress() ? Timestamps.now().plus(saga.lease()) : null);
    }
}
