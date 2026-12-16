package com.fintech.notification.notification;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record NotificationPage(List<NotificationResponse> notifications, @Nullable UUID nextBefore) {
}
