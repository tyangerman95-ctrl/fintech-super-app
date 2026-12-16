package com.fintech.notification.notification;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

record DeliveryResponse(String channel, String status, int attempts, @Nullable Instant sentAt) {
}
