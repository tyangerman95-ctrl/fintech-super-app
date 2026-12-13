package com.fintech.processing.payment;

import java.time.Instant;
import java.util.UUID;

public record Payment(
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
        String actorId,
        Instant createdAt) {

    public long refundableAmount() {
        return amount - refundedAmount;
    }
}
