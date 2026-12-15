package com.fintech.acquiring.cardrefund;

import java.time.Instant;
import java.util.UUID;

public record CardRefundResponse(
        UUID id,
        UUID cardPaymentId,
        long amount,
        String currency,
        CardRefundStatus status,
        Instant createdAt) {
}
