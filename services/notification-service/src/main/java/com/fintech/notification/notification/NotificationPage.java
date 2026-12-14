package com.fintech.notification.notification;

import java.util.List;
import java.util.UUID;

record NotificationPage(List<NotificationResponse> notifications, UUID nextBefore) {
}
