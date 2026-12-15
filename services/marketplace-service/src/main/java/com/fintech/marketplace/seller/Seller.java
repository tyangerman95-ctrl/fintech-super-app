package com.fintech.marketplace.seller;

import java.time.Instant;
import java.util.UUID;

public record Seller(
        UUID id,
        String userId,
        String shopName,
        String currency,
        UUID escrowAccountId,
        UUID payoutAccountId,
        Instant createdAt) {
}
