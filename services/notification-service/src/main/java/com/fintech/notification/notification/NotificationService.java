package com.fintech.notification.notification;

import com.fintech.notification.common.Ids;
import com.fintech.notification.common.Timestamps;
import com.fintech.notification.delivery.Deliveries;
import com.fintech.notification.preference.PreferenceService;
import com.fintech.notification.preference.Preferences;
import com.fintech.notification.template.RenderedMessage;
import com.fintech.notification.template.Templates;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final PreferenceService preferences;
    private final Templates templates;
    private final NotificationRepository notifications;
    private final Deliveries deliveries;

    NotificationService(PreferenceService preferences, Templates templates, NotificationRepository notifications,
            Deliveries deliveries) {
        this.preferences = preferences;
        this.templates = templates;
        this.notifications = notifications;
        this.deliveries = deliveries;
    }

    @Transactional
    void accept(UUID eventId, Instant requestedAt, NotificationRequest request) {
        Preferences userPreferences = preferences.of(request.userId());
        RenderedMessage message = templates.render(request.template(), userPreferences.locale(), request.params(),
                request.money());
        Instant now = Timestamps.now();
        Notification notification = new Notification(Ids.newId(), request.idempotencyKey(), request.userId(),
                request.template(), message.locale(), message.title(), message.body(), requestedAt, now, eventId);
        if (notifications.insert(notification)) {
            deliveries.schedule(notification.id(), userPreferences.channels(), now);
        } else {
            log.info("Notification {} already accepted", request.idempotencyKey());
        }
    }
}
