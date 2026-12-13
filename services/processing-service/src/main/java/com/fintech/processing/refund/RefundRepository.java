package com.fintech.processing.refund;

import com.fintech.processing.common.Audit;
import com.fintech.processing.common.Timestamps;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class RefundRepository {

    private final JdbcClient jdbc;

    RefundRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void insert(Refund refund, Audit audit, double leaseSeconds) {
        jdbc.sql("""
                        INSERT INTO refunds (id, payment_id, amount, currency, status, next_attempt_at,
                                             created_at, updated_at, request_id, actor_id)
                        VALUES (:id, :paymentId, :amount, :currency, :status, now() + make_interval(secs => :lease),
                                :createdAt, :createdAt, :requestId, :actorId)
                        """)
                .param("id", refund.id())
                .param("paymentId", refund.paymentId())
                .param("amount", refund.amount())
                .param("currency", refund.currency())
                .param("status", refund.status().name())
                .param("lease", leaseSeconds)
                .param("createdAt", Timestamps.toDatabase(refund.createdAt()))
                .param("requestId", audit.requestId())
                .param("actorId", audit.actorId())
                .update();
    }

    Optional<Refund> findById(UUID id) {
        return jdbc.sql("""
                        SELECT id, payment_id, amount, currency, status, ledger_transaction_id, failure_reason,
                               actor_id, created_at
                        FROM refunds
                        WHERE id = :id
                        """)
                .param("id", id)
                .query(RefundRepository::map)
                .optional();
    }

    boolean complete(UUID id, UUID ledgerTransactionId) {
        return jdbc.sql("""
                        UPDATE refunds
                        SET status = 'COMPLETED', ledger_transaction_id = :transactionId, next_attempt_at = NULL,
                            updated_at = now()
                        WHERE id = :id AND status = 'NEW'
                        """)
                .param("id", id)
                .param("transactionId", ledgerTransactionId)
                .update() == 1;
    }

    boolean fail(UUID id, String reason) {
        return jdbc.sql("""
                        UPDATE refunds
                        SET status = 'FAILED', failure_reason = :reason, next_attempt_at = NULL, updated_at = now()
                        WHERE id = :id AND status = 'NEW'
                        """)
                .param("id", id)
                .param("reason", reason == null || reason.length() <= 500 ? reason : reason.substring(0, 500))
                .update() == 1;
    }

    void scheduleRetry(UUID id, double baseSeconds, double maxSeconds) {
        jdbc.sql("""
                        UPDATE refunds
                        SET attempts = attempts + 1,
                            next_attempt_at = now() + make_interval(
                                secs => LEAST(:base * power(2, LEAST(attempts, 20)), :max)),
                            updated_at = now()
                        WHERE id = :id AND status = 'NEW'
                        """)
                .param("id", id)
                .param("base", baseSeconds)
                .param("max", maxSeconds)
                .update();
    }

    List<UUID> claimDue(int limit, double leaseSeconds) {
        return jdbc.sql("""
                        UPDATE refunds
                        SET next_attempt_at = now() + make_interval(secs => :lease)
                        WHERE id IN (
                            SELECT id FROM refunds
                            WHERE next_attempt_at <= now()
                            ORDER BY next_attempt_at
                            LIMIT :limit
                            FOR UPDATE SKIP LOCKED)
                        RETURNING id
                        """)
                .param("lease", leaseSeconds)
                .param("limit", limit)
                .query(UUID.class)
                .list();
    }

    private static Refund map(ResultSet rs, int row) throws SQLException {
        return new Refund(
                rs.getObject("id", UUID.class),
                rs.getObject("payment_id", UUID.class),
                rs.getLong("amount"),
                rs.getString("currency"),
                RefundStatus.valueOf(rs.getString("status")),
                rs.getObject("ledger_transaction_id", UUID.class),
                rs.getString("failure_reason"),
                rs.getString("actor_id"),
                Timestamps.fromDatabase(rs, "created_at"));
    }
}
