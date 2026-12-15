package com.fintech.marketplace.order;

import java.time.Instant;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        UUID productId,
        String productTitle,
        int quantity,
        long amount,
        String currency,
        OrderView status,
        String failureReason,
        Instant createdAt) {

    static OrderResponse from(Order order) {
        return new OrderResponse(order.id(), order.productId(), order.productTitle(), order.quantity(),
                order.amount(), order.currency(), order.status().view(), order.failureReason(), order.createdAt());
    }
}
