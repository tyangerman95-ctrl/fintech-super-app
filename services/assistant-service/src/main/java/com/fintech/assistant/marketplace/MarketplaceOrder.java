package com.fintech.assistant.marketplace;

import java.time.Instant;

public record MarketplaceOrder(String productTitle, int quantity, long amount, String currency, String status,
        Instant createdAt) {
}
