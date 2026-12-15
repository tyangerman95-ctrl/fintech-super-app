package com.fintech.marketplace.seller;

import java.time.Instant;
import java.util.UUID;

public record SellerResponse(UUID id, String shopName, String currency, UUID payoutAccountId, Instant createdAt) {

    static SellerResponse from(Seller seller) {
        return new SellerResponse(seller.id(), seller.shopName(), seller.currency(), seller.payoutAccountId(),
                seller.createdAt());
    }
}
