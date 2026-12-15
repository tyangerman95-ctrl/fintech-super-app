package com.fintech.marketplace.order;

import java.util.UUID;

record Payment(UUID id, String status, String failureReason) {

    boolean captured() {
        return "CAPTURED".equals(status);
    }

    boolean refused() {
        return "FAILED".equals(status) || "COMPENSATED".equals(status);
    }
}
