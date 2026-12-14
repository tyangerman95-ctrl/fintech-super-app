package com.fintech.bank.transfer;

import java.time.Instant;
import java.util.UUID;

record PaymentEvent(UUID eventId, String type, UUID paymentId, UUID payerAccountId, Instant occurredAt) {

    static final String PAYMENT_CAPTURED = "PaymentCaptured";

    boolean captured() {
        return PAYMENT_CAPTURED.equals(type);
    }
}
