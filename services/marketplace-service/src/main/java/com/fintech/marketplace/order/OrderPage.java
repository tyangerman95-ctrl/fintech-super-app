package com.fintech.marketplace.order;

import java.util.List;
import java.util.UUID;

public record OrderPage(List<OrderResponse> orders, UUID nextBefore) {

    static OrderPage of(List<Order> orders, int limit) {
        return new OrderPage(orders.stream().map(OrderResponse::from).toList(),
                orders.size() < limit ? null : orders.getLast().id());
    }
}
