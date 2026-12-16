package com.fintech.marketplace.product;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record Product(
        UUID id,
        UUID sellerId,
        String shopName,
        String title,
        @Nullable String description,
        long price,
        String currency,
        int stock,
        Instant createdAt) {
}
