package com.fintech.marketplace.order;

import java.util.UUID;

record CardPayment(UUID id, String status, String declineReason) {

    boolean captured() {
        return "CAPTURED".equals(status);
    }

    boolean declined() {
        return "DECLINED".equals(status);
    }
}
