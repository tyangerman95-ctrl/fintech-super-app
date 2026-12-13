package com.fintech.processing.payment;

import java.util.UUID;

record PaymentEvent(
        UUID paymentId,
        UUID payerAccountId,
        UUID payeeAccountId,
        long amount,
        String currency,
        PaymentStatus status,
        UUID ledgerTransactionId,
        String failureReason) {

    static PaymentEvent from(Payment payment) {
        return new PaymentEvent(payment.id(), payment.payerAccountId(), payment.payeeAccountId(), payment.amount(),
                payment.currency(), payment.status(), payment.ledgerTransactionId(), payment.failureReason());
    }
}
