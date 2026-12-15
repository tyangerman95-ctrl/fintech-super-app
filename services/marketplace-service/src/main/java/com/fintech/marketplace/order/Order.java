package com.fintech.marketplace.order;

import java.time.Instant;
import java.util.UUID;

record Order(
        UUID id,
        String buyerId,
        UUID sellerId,
        UUID productId,
        String productTitle,
        int quantity,
        long amount,
        String currency,
        String cardToken,
        OrderStatus status,
        UUID cardPaymentId,
        UUID paymentId,
        UUID refundId,
        UUID payoutId,
        String failureReason,
        int keyRevision,
        int attempts,
        Instant createdAt) {

    String stepKey(String step) {
        return "marketplace-order-" + id + "-" + step + "-" + keyRevision;
    }
}
