package com.fintech.notification.notification;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

record NotificationResponse(UUID id, String template, String title, String body, Instant requestedAt,
        List<DeliveryResponse> deliveries) {
}
