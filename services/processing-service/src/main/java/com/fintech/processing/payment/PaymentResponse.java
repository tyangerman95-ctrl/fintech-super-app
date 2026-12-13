package com.fintech.processing.payment;

import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(
        UUID id,
        UUID payerAccountId,
        UUID payeeAccountId,
        long amount,
        String currency,
        PaymentStatus status,
        UUID holdId,
        UUID ledgerTransactionId,
        long refundedAmount,
        String failureReason,
        Instant createdAt) {

    static PaymentResponse from(Payment payment) {
        return new PaymentResponse(payment.id(), payment.payerAccountId(), payment.payeeAccountId(), payment.amount(),
                payment.currency(), payment.status(), payment.holdId(), payment.ledgerTransactionId(),
                payment.refundedAmount(), payment.failureReason(), payment.createdAt());
    }
}
