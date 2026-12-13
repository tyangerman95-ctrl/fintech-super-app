package com.fintech.processing.refund;

import java.time.Instant;
import java.util.UUID;

public record RefundResponse(
        UUID id,
        UUID paymentId,
        long amount,
        String currency,
        RefundStatus status,
        UUID ledgerTransactionId,
        String failureReason,
        Instant createdAt) {

    static RefundResponse from(Refund refund) {
        return new RefundResponse(refund.id(), refund.paymentId(), refund.amount(), refund.currency(),
                refund.status(), refund.ledgerTransactionId(), refund.failureReason(), refund.createdAt());
    }
}
