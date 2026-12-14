package com.fintech.notification.notification;

import com.fintech.notification.common.ReadDataSourceConfiguration;
import com.fintech.notification.common.Timestamps;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class NotificationHistory {

    private final JdbcClient jdbc;

    NotificationHistory(@Qualifier(ReadDataSourceConfiguration.READ) JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(transactionManager = ReadDataSourceConfiguration.TRANSACTION_MANAGER, readOnly = true)
    List<NotificationResponse> page(String userId, UUID before, int limit) {
        List<Row> rows = jdbc.sql("""
                        SELECT id, template, title, body, requested_at
                        FROM notifications
                        WHERE user_id = :userId AND (CAST(:before AS uuid) IS NULL OR id < :before)
                        ORDER BY id DESC
                        LIMIT :limit
                        """)
                .param("userId", userId)
                .param("before", before)
                .param("limit", limit)
                .query((rs, rowNum) -> new Row(rs.getObject("id", UUID.class), rs.getString("template"),
                        rs.getString("title"), rs.getString("body"), Timestamps.fromDatabase(rs, "requested_at")))
                .list();
        Map<UUID, List<DeliveryResponse>> deliveries = deliveries(rows.stream().map(Row::id).toList());
        return rows.stream()
                .map(row -> new NotificationResponse(row.id(), row.template(), row.title(), row.body(),
                        row.requestedAt(), deliveries.getOrDefault(row.id(), List.of())))
                .toList();
    }

    private Map<UUID, List<DeliveryResponse>> deliveries(List<UUID> notificationIds) {
        if (notificationIds.isEmpty()) {
            return Map.of();
        }
        return jdbc.sql("""
                        SELECT notification_id, channel, status, attempts, sent_at
                        FROM deliveries
                        WHERE notification_id IN (:ids)
                        ORDER BY channel
                        """)
                .param("ids", notificationIds)
                .query((rs, rowNum) -> Map.entry(rs.getObject("notification_id", UUID.class),
                        new DeliveryResponse(rs.getString("channel"), rs.getString("status"), rs.getInt("attempts"),
                                rs.getObject("sent_at") == null ? null : Timestamps.fromDatabase(rs, "sent_at"))))
                .list()
                .stream()
                .collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
    }

    private record Row(UUID id, String template, String title, String body, Instant requestedAt) {
    }
}
