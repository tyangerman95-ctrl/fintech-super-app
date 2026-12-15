package com.fintech.marketplace.order;

import java.util.Arrays;
import java.util.List;

enum OrderStatus {
    CHARGING_CARD(OrderView.PROCESSING, true),
    RECORDING_PAYMENT(OrderView.PROCESSING, true),
    REVERSING_CHARGE(OrderView.PROCESSING, true),
    PAID(OrderView.PAID, false),
    RETURNING_FUNDS(OrderView.REFUNDING, true),
    REFUNDING_CARD(OrderView.REFUNDING, true),
    PAYING_OUT(OrderView.PAYING_OUT, true),
    COMPLETED(OrderView.COMPLETED, false),
    REFUNDED(OrderView.REFUNDED, false),
    FAILED(OrderView.FAILED, false);

    private final OrderView view;
    private final boolean inProgress;

    OrderStatus(OrderView view, boolean inProgress) {
        this.view = view;
        this.inProgress = inProgress;
    }

    OrderView view() {
        return view;
    }

    boolean isInProgress() {
        return inProgress;
    }

    static List<String> namesInProgress() {
        return Arrays.stream(values()).filter(OrderStatus::isInProgress).map(Enum::name).toList();
    }
}
