package com.fintech.notification.notification;

import java.time.Instant;

record DeliveryResponse(String channel, String status, int attempts, Instant sentAt) {
}
