package com.fintech.marketplace.common;

import com.fintech.idempotency.InvalidIdempotencyKeyException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

public final class IdempotencyKeys {

    private static final int MAX_KEY_LENGTH = 100;

    private IdempotencyKeys() {
    }

    public static String scoped(String userId, String key) {
        if (key == null || key.isBlank() || key.length() > MAX_KEY_LENGTH) {
            throw new InvalidIdempotencyKeyException(MAX_KEY_LENGTH);
        }
        return UUID.nameUUIDFromBytes((userId + "\n" + key).getBytes(StandardCharsets.UTF_8)).toString();
    }
}
