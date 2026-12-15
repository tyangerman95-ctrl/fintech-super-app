package com.fintech.marketplace.order;

import java.util.UUID;

record Refund(UUID id, String status, String failureReason) {

    boolean completed() {
        return "COMPLETED".equals(status);
    }

    boolean refused() {
        return "FAILED".equals(status);
    }
}
