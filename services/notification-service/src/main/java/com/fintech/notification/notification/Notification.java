package com.fintech.notification.notification;

import java.time.Instant;
import java.util.UUID;

record Notification(UUID id, String idempotencyKey, String userId, String template, String locale, String title,
        String body, Instant requestedAt, Instant createdAt, UUID eventId) {
}
