package com.fintech.processing.payment;

import com.fintech.processing.accounts.AccountsClient;
import com.fintech.processing.accounts.AccountsConflictException;
import com.fintech.processing.accounts.AccountsException;
import com.fintech.processing.accounts.AccountsHold;
import com.fintech.processing.accounts.AccountsRejectedException;
import com.fintech.processing.common.SagaProperties;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class PaymentSaga {

    private static final Logger log = LoggerFactory.getLogger(PaymentSaga.class);

    private final PaymentRepository payments;
    private final AccountsClient accounts;
    private final PaymentEvents events;
    private final SagaProperties saga;
    private final TransactionTemplate transaction;

    PaymentSaga(PaymentRepository payments, AccountsClient accounts, PaymentEvents events, SagaProperties saga,
            PlatformTransactionManager transactionManager) {
        this.payments = payments;
        this.accounts = accounts;
        this.events = events;
        this.saga = saga;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public void advance(UUID paymentId) {
        Payment payment = load(paymentId);
        while (!payment.status().isFinal()) {
            try {
                step(payment);
            } catch (AccountsException e) {
                log.warn("Payment {} in status {} will be retried: {}", payment.id(), payment.status(), e.getMessage());
                payments.scheduleRetry(payment.id(), payment.status(), saga.backoffBaseSeconds(),
                        saga.backoffMaxSeconds());
                return;
            }
            Payment next = load(paymentId);
            if (next.status() == payment.status()) {
                return;
            }
            payment = next;
        }
    }

    private void step(Payment payment) {
        switch (payment.status()) {
            case NEW -> authorize(payment);
            case AUTHORIZED -> capture(payment);
            case COMPENSATING -> compensate(payment);
            default -> throw new IllegalStateException("Payment " + payment.id() + " is already final");
        }
    }

    private void authorize(Payment payment) {
        AccountsHold hold;
        try {
            hold = accounts.createHold(stepKey(payment, "hold"), payment.actorId(), payment.payerAccountId(),
                    payment.amount(), payment.currency());
        } catch (AccountsRejectedException e) {
            finish(payment.id(), "PaymentFailed", () -> payments.fail(payment.id(), e.getMessage()));
            return;
        }
        payments.authorize(payment.id(), hold.id());
    }

    private void capture(Payment payment) {
        AccountsHold hold;
        try {
            hold = accounts.captureHold(stepKey(payment, "capture"), payment.actorId(), payment.holdId(),
                    payment.payeeAccountId());
        } catch (AccountsRejectedException e) {
            payments.startCompensation(payment.id(), e.getMessage());
            return;
        } catch (AccountsConflictException e) {
            reconcile(payment);
            return;
        }
        markCaptured(payment, hold.ledgerTransactionId());
    }

    private void compensate(Payment payment) {
        try {
            accounts.releaseHold(stepKey(payment, "release"), payment.actorId(), payment.holdId());
        } catch (AccountsConflictException e) {
            reconcile(payment);
            return;
        }
        markCompensated(payment);
    }

    private void reconcile(Payment payment) {
        AccountsHold hold = accounts.getHold(payment.holdId());
        switch (hold.status()) {
            case CAPTURED -> markCaptured(payment, hold.ledgerTransactionId());
            case RELEASED -> markCompensated(payment);
            case ACTIVE -> throw new AccountsConflictException("Hold " + hold.id() + " is still being processed");
        }
    }

    private void markCaptured(Payment payment, UUID ledgerTransactionId) {
        finish(payment.id(), "PaymentCaptured",
                () -> payments.capture(payment.id(), payment.status(), ledgerTransactionId));
    }

    private void markCompensated(Payment payment) {
        finish(payment.id(), "PaymentCompensated", () -> payments.compensate(payment.id(), payment.status()));
    }

    private void finish(UUID paymentId, String eventType, Transition transition) {
        transaction.executeWithoutResult(status -> {
            if (transition.apply()) {
                events.publish(eventType, load(paymentId));
            }
        });
    }

    private Payment load(UUID id) {
        return payments.findById(id).orElseThrow(() -> new PaymentNotFoundException(id));
    }

    private static String stepKey(Payment payment, String step) {
        return "payment-" + payment.id() + "-" + step;
    }

    @FunctionalInterface
    private interface Transition {
        boolean apply();
    }
}
