package com.fintech.marketplace.notification;

import com.fintech.outbox.OutboxWriter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class NotificationRequests {

    public static final String TOPIC = "notification.requested.v1";
    public static final String NOTIFICATION_REQUESTED = "NotificationRequested";

    private final OutboxWriter outbox;

    NotificationRequests(OutboxWriter outbox) {
        this.outbox = outbox;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void request(NotificationRequest request) {
        outbox.append(TOPIC, request.userId(), NOTIFICATION_REQUESTED, request);
    }
}
