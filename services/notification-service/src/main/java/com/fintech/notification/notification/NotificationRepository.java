package com.fintech.notification.notification;

import com.fintech.notification.common.Timestamps;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class NotificationRepository {

    private final JdbcClient jdbc;

    NotificationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    boolean insert(Notification notification) {
        return jdbc.sql("""
                        INSERT INTO notifications (id, idempotency_key, user_id, template, locale, title, body,
                                                   requested_at, created_at, event_id)
                        VALUES (:id, :key, :userId, :template, :locale, :title, :body,
                                :requestedAt, :createdAt, :eventId)
                        ON CONFLICT (idempotency_key) DO NOTHING
                        """)
                .param("id", notification.id())
                .param("key", notification.idempotencyKey())
                .param("userId", notification.userId())
                .param("template", notification.template())
                .param("locale", notification.locale())
                .param("title", notification.title())
                .param("body", notification.body())
                .param("requestedAt", Timestamps.toDatabase(notification.requestedAt()))
                .param("createdAt", Timestamps.toDatabase(notification.createdAt()))
                .param("eventId", notification.eventId())
                .update() == 1;
    }
}
