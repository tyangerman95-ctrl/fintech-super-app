package com.fintech.notification.notification;

import com.fintech.notification.template.Money;
import java.util.Map;

record NotificationRequest(String idempotencyKey, String userId, String template, Map<String, String> params,
        Map<String, Money> money) {

    private static final int MAX_KEY_LENGTH = 200;
    private static final int MAX_USER_ID_LENGTH = 100;

    NotificationRequest {
        require(idempotencyKey, "idempotencyKey", MAX_KEY_LENGTH);
        require(userId, "userId", MAX_USER_ID_LENGTH);
        require(template, "template", MAX_KEY_LENGTH);
        params = params == null ? Map.of() : Map.copyOf(params);
        money = money == null ? Map.of() : Map.copyOf(money);
    }

    private static void require(String value, String name, int maxLength) {
        if (value == null || value.isBlank() || value.length() > maxLength) {
            throw new IllegalArgumentException(name + " must be 1.." + maxLength + " characters");
        }
    }
}
