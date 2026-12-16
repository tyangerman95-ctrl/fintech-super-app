package com.fintech.marketplace.order;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record OrderPage(List<OrderResponse> orders, @Nullable UUID nextBefore) {

    static OrderPage of(List<Order> orders, int limit) {
        return new OrderPage(orders.stream().map(OrderResponse::from).toList(),
                orders.size() < limit ? null : orders.getLast().id());
    }
}
