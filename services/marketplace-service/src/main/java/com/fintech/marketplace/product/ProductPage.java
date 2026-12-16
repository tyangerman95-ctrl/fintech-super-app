package com.fintech.marketplace.product;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record ProductPage(List<Product> products, @Nullable UUID nextBefore) {

    static ProductPage of(List<Product> products, int limit) {
        return new ProductPage(products, products.size() < limit ? null : products.getLast().id());
    }
}
