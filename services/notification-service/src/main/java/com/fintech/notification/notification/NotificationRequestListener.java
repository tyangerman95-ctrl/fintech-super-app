package com.fintech.notification.notification;

import java.time.Instant;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
class NotificationRequestListener {

    static final String TOPIC = "notification.requested.v1";
    static final String NOTIFICATION_REQUESTED = "NotificationRequested";

    private final JsonMapper jsonMapper;
    private final NotificationService notifications;

    NotificationRequestListener(JsonMapper jsonMapper, NotificationService notifications) {
        this.jsonMapper = jsonMapper;
        this.notifications = notifications;
    }

    @KafkaListener(topics = TOPIC, groupId = "${notification.requests.consumer-group}")
    void on(ConsumerRecord<String, String> record) {
        JsonNode envelope = jsonMapper.readTree(record.value());
        if (NOTIFICATION_REQUESTED.equals(envelope.path("type").asString())) {
            NotificationRequest request = jsonMapper.treeToValue(envelope.get("payload"), NotificationRequest.class);
            notifications.accept(UUID.fromString(envelope.path("eventId").asString()),
                    Instant.parse(envelope.path("occurredAt").asString()), request);
        }
    }
}
