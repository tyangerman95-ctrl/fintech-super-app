package com.fintech.processing.refund;

import java.time.Instant;
import java.util.UUID;

record Refund(
        UUID id,
        UUID paymentId,
        long amount,
        String currency,
        RefundStatus status,
        UUID ledgerTransactionId,
        String failureReason,
        String actorId,
        Instant createdAt) {
}
