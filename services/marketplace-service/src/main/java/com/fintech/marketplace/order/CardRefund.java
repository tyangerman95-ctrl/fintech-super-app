package com.fintech.marketplace.order;

import java.util.UUID;

record CardRefund(UUID id, String status) {

    boolean completed() {
        return "COMPLETED".equals(status);
    }
}
