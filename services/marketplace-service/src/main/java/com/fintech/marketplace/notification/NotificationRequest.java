package com.fintech.marketplace.notification;

import java.util.Map;

public record NotificationRequest(String idempotencyKey, String userId, String template, Map<String, String> params,
        Map<String, Money> money) {
}
