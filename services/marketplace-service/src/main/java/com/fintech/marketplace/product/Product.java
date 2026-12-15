package com.fintech.marketplace.product;

import java.time.Instant;
import java.util.UUID;

public record Product(
        UUID id,
        UUID sellerId,
        String shopName,
        String title,
        String description,
        long price,
        String currency,
        int stock,
        Instant createdAt) {
}
