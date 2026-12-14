package com.fintech.notification.delivery;

import com.fintech.notification.common.Timestamps;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class DeliveryRepository {

    private static final int MAX_ERROR_LENGTH = 500;

    private final JdbcClient jdbc;

    DeliveryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void insert(UUID id, UUID notificationId, Channel channel, Instant now) {
        jdbc.sql("""
                        INSERT INTO deliveries (id, notification_id, channel, status, next_attempt_at, created_at)
                        VALUES (:id, :notificationId, :channel, 'PENDING', :now, :now)
                        """)
                .param("id", id)
                .param("notificationId", notificationId)
                .param("channel", channel.name())
                .param("now", Timestamps.toDatabase(now))
                .update();
    }

    List<ClaimedDelivery> claimDue(Instant now, int limit, Duration lease) {
        return jdbc.sql("""
                        WITH due AS (
                            SELECT id, in_flight AS interrupted
                            FROM deliveries
                            WHERE status = 'PENDING' AND next_attempt_at <= :now
                            ORDER BY next_attempt_at
                            LIMIT :limit
                            FOR UPDATE SKIP LOCKED)
                        UPDATE deliveries d
                        SET in_flight = true, claimed_at = :now, attempts = d.attempts + 1,
                            next_attempt_at = :leaseUntil
                        FROM due, notifications n
                        WHERE d.id = due.id AND n.id = d.notification_id
                        RETURNING d.id, d.notification_id, n.user_id, d.channel, n.title, n.body, d.attempts,
                                  due.interrupted
                        """)
                .param("now", Timestamps.toDatabase(now))
                .param("leaseUntil", Timestamps.toDatabase(now.plus(lease)))
                .param("limit", limit)
                .query((rs, rowNum) -> new ClaimedDelivery(
                        new OutgoingMessage(
                                rs.getObject("id", UUID.class),
                                rs.getObject("notification_id", UUID.class),
                                rs.getString("user_id"),
                                Channel.valueOf(rs.getString("channel")),
                                rs.getString("title"),
                                rs.getString("body"),
                                rs.getInt("attempts")),
                        rs.getBoolean("interrupted")))
                .list();
    }

    void markSent(UUID id, Instant sentAt) {
        finish(id, "SENT", null, sentAt);
    }

    void markFailed(UUID id, String error) {
        finish(id, "FAILED", error, null);
    }

    void markUncertain(UUID id, String error) {
        finish(id, "UNCERTAIN", error, null);
    }

    void markForRetry(UUID id, String error, Instant nextAttemptAt) {
        jdbc.sql("""
                        UPDATE deliveries
                        SET in_flight = false, last_error = :error, next_attempt_at = :nextAttemptAt
                        WHERE id = :id AND status = 'PENDING'
                        """)
                .param("id", id)
                .param("error", truncate(error))
                .param("nextAttemptAt", Timestamps.toDatabase(nextAttemptAt))
                .update();
    }

    long count(DeliveryStatus status) {
        return jdbc.sql("SELECT count(*) FROM deliveries WHERE status = :status")
                .param("status", status.name())
                .query(Long.class)
                .single();
    }

    private void finish(UUID id, String status, String error, Instant sentAt) {
        jdbc.sql("""
                        UPDATE deliveries
                        SET status = :status, in_flight = false, last_error = :error, sent_at = :sentAt
                        WHERE id = :id AND status = 'PENDING'
                        """)
                .param("id", id)
                .param("status", status)
                .param("error", error == null ? null : truncate(error))
                .param("sentAt", sentAt == null ? null : Timestamps.toDatabase(sentAt))
                .update();
    }

    private static String truncate(String error) {
        return error.length() > MAX_ERROR_LENGTH ? error.substring(0, MAX_ERROR_LENGTH) : error;
    }
}
