package com.fintech.bank.transfer;

import com.fintech.bank.common.Timestamps;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class PaymentEventInbox {

    static final String PENDING = "PENDING";
    static final String PROCESSED = "PROCESSED";
    static final String NEEDS_ATTENTION = "NEEDS_ATTENTION";

    private static final int MAX_ERROR_LENGTH = 500;
    private static final RowMapper<InboxEntry> ENTRY = (rs, rowNum) -> new InboxEntry(
            new PaymentEvent(
                    rs.getObject("event_id", UUID.class),
                    rs.getString("event_type"),
                    rs.getObject("payment_id", UUID.class),
                    rs.getObject("payer_account_id", UUID.class),
                    Timestamps.fromDatabase(rs, "occurred_at")),
            rs.getInt("attempts"));

    private final JdbcClient jdbc;

    PaymentEventInbox(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    boolean insert(PaymentEvent event, Instant now) {
        return jdbc.sql("""
                        INSERT INTO payment_event_inbox (event_id, event_type, payment_id, payer_account_id,
                                                         occurred_at, status, next_attempt_at, received_at)
                        VALUES (:eventId, :type, :paymentId, :payerAccountId, :occurredAt, 'PENDING', :now, :now)
                        ON CONFLICT (event_id) DO NOTHING
                        """)
                .param("eventId", event.eventId())
                .param("type", event.type())
                .param("paymentId", event.paymentId())
                .param("payerAccountId", event.payerAccountId())
                .param("occurredAt", Timestamps.toDatabase(event.occurredAt()))
                .param("now", Timestamps.toDatabase(now))
                .update() == 1;
    }

    List<UUID> claimDue(Instant now, int limit, Duration lease) {
        return jdbc.sql("""
                        UPDATE payment_event_inbox
                        SET next_attempt_at = :leaseUntil
                        WHERE event_id IN (
                            SELECT event_id FROM payment_event_inbox
                            WHERE status = 'PENDING' AND next_attempt_at <= :now
                            ORDER BY next_attempt_at
                            LIMIT :limit
                            FOR UPDATE SKIP LOCKED)
                        RETURNING event_id
                        """)
                .param("now", Timestamps.toDatabase(now))
                .param("leaseUntil", Timestamps.toDatabase(now.plus(lease)))
                .param("limit", limit)
                .query(UUID.class)
                .list();
    }

    Optional<InboxEntry> lockPending(UUID eventId) {
        return jdbc.sql("""
                        SELECT event_id, event_type, payment_id, payer_account_id, occurred_at, attempts
                        FROM payment_event_inbox
                        WHERE event_id = :eventId AND status = 'PENDING'
                        FOR UPDATE
                        """)
                .param("eventId", eventId)
                .query(ENTRY)
                .optional();
    }

    void markProcessed(UUID eventId, int attempts, Instant now) {
        jdbc.sql("""
                        UPDATE payment_event_inbox
                        SET status = 'PROCESSED', attempts = :attempts, processed_at = :now, last_error = NULL
                        WHERE event_id = :eventId
                        """)
                .param("eventId", eventId)
                .param("attempts", attempts)
                .param("now", Timestamps.toDatabase(now))
                .update();
    }

    void markForRetry(UUID eventId, int attempts, String error, Instant nextAttemptAt) {
        jdbc.sql("""
                        UPDATE payment_event_inbox
                        SET attempts = :attempts, last_error = :error, next_attempt_at = :nextAttemptAt
                        WHERE event_id = :eventId
                        """)
                .param("eventId", eventId)
                .param("attempts", attempts)
                .param("error", truncate(error))
                .param("nextAttemptAt", Timestamps.toDatabase(nextAttemptAt))
                .update();
    }

    void markNeedsAttention(UUID eventId, int attempts, String error) {
        jdbc.sql("""
                        UPDATE payment_event_inbox
                        SET status = 'NEEDS_ATTENTION', attempts = :attempts, last_error = :error
                        WHERE event_id = :eventId
                        """)
                .param("eventId", eventId)
                .param("attempts", attempts)
                .param("error", truncate(error))
                .update();
    }

    long count(String status) {
        return jdbc.sql("SELECT count(*) FROM payment_event_inbox WHERE status = :status")
                .param("status", status)
                .query(Long.class)
                .single();
    }

    int deleteProcessedBefore(Instant before) {
        return jdbc.sql("DELETE FROM payment_event_inbox WHERE status = 'PROCESSED' AND processed_at < :before")
                .param("before", Timestamps.toDatabase(before))
                .update();
    }

    private static String truncate(String error) {
        return error.length() > MAX_ERROR_LENGTH ? error.substring(0, MAX_ERROR_LENGTH) : error;
    }

    record InboxEntry(PaymentEvent event, int attempts) {
    }
}
