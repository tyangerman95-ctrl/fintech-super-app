package com.fintech.notification.notification;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/notifications")
class NotificationController {

    private final NotificationHistory history;

    NotificationController(NotificationHistory history) {
        this.history = history;
    }

    @GetMapping
    NotificationPage list(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) UUID before,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        List<NotificationResponse> notifications = history.page(jwt.getSubject(), before, limit);
        UUID nextBefore = notifications.size() == limit ? notifications.getLast().id() : null;
        return new NotificationPage(notifications, nextBefore);
    }
}
