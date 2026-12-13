package com.fintech.processing.refund;

import com.fintech.processing.accounts.AccountsClient;
import com.fintech.processing.accounts.AccountsException;
import com.fintech.processing.accounts.AccountsLedgerTransaction;
import com.fintech.processing.accounts.AccountsRejectedException;
import com.fintech.processing.common.SagaProperties;
import com.fintech.processing.payment.Payment;
import com.fintech.processing.payment.PaymentEvents;
import com.fintech.processing.payment.PaymentNotFoundException;
import com.fintech.processing.payment.PaymentRepository;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
class RefundSaga {

    private static final Logger log = LoggerFactory.getLogger(RefundSaga.class);

    private final RefundRepository refunds;
    private final PaymentRepository payments;
    private final AccountsClient accounts;
    private final PaymentEvents events;
    private final SagaProperties saga;
    private final TransactionTemplate transaction;

    RefundSaga(RefundRepository refunds, PaymentRepository payments, AccountsClient accounts, PaymentEvents events,
            SagaProperties saga, PlatformTransactionManager transactionManager) {
        this.refunds = refunds;
        this.payments = payments;
        this.accounts = accounts;
        this.events = events;
        this.saga = saga;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    void advance(UUID refundId) {
        Refund refund = load(refundId);
        if (refund.status() != RefundStatus.NEW) {
            return;
        }
        Payment payment = payments.findById(refund.paymentId())
                .orElseThrow(() -> new PaymentNotFoundException(refund.paymentId()));

        AccountsLedgerTransaction transaction;
        try {
            transaction = accounts.postLedgerTransaction("refund-" + refund.id(), refund.actorId(),
                    payment.payeeAccountId(), payment.payerAccountId(), refund.amount(), refund.currency());
        } catch (AccountsRejectedException e) {
            fail(refund, payment, e.getMessage());
            return;
        } catch (AccountsException e) {
            log.warn("Refund {} will be retried: {}", refund.id(), e.getMessage());
            refunds.scheduleRetry(refund.id(), saga.backoffBaseSeconds(), saga.backoffMaxSeconds());
            return;
        }
        complete(refund, payment, transaction.id());
    }

    private void complete(Refund refund, Payment payment, UUID ledgerTransactionId) {
        this.transaction.executeWithoutResult(status -> {
            if (refunds.complete(refund.id(), ledgerTransactionId)) {
                publish("PaymentRefunded", refund.id(), payment);
            }
        });
    }

    private void fail(Refund refund, Payment payment, String reason) {
        this.transaction.executeWithoutResult(status -> {
            if (refunds.fail(refund.id(), reason)) {
                payments.changeRefundedAmount(payment.id(), -refund.amount());
                publish("RefundFailed", refund.id(), payment);
            }
        });
    }

    private void publish(String type, UUID refundId, Payment payment) {
        events.publish(type, payment.payerAccountId(), RefundEvent.from(load(refundId), payment));
    }

    private Refund load(UUID id) {
        return refunds.findById(id).orElseThrow(() -> new RefundNotFoundException(id));
    }
}
