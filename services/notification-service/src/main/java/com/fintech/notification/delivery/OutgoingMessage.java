package com.fintech.notification.delivery;

import java.util.UUID;

public record OutgoingMessage(UUID deliveryId, UUID notificationId, String userId, Channel channel, String title,
        String body, int attempt) {

    public String idempotencyKey() {
        return deliveryId.toString();
    }
}
