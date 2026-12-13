package com.fintech.processing.payment;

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
public class PaymentRepository {

    private static final String COLUMNS = """
            id, payer_account_id, payee_account_id, amount, currency, status, hold_id, ledger_transaction_id,
            refunded_amount, failure_reason, actor_id, created_at
            """;

    private final JdbcClient jdbc;

    public PaymentRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void insert(Payment payment, Audit audit, double leaseSeconds) {
        jdbc.sql("""
                        INSERT INTO payments (id, payer_account_id, payee_account_id, amount, currency, status,
                                              next_attempt_at, created_at, updated_at, request_id, actor_id)
                        VALUES (:id, :payer, :payee, :amount, :currency, :status,
                                now() + make_interval(secs => :lease), :createdAt, :createdAt, :requestId, :actorId)
                        """)
                .param("id", payment.id())
                .param("payer", payment.payerAccountId())
                .param("payee", payment.payeeAccountId())
                .param("amount", payment.amount())
                .param("currency", payment.currency())
                .param("status", payment.status().name())
                .param("lease", leaseSeconds)
                .param("createdAt", Timestamps.toDatabase(payment.createdAt()))
                .param("requestId", audit.requestId())
                .param("actorId", audit.actorId())
                .update();
    }

    public Optional<Payment> findById(UUID id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM payments WHERE id = :id")
                .param("id", id)
                .query(PaymentRepository::map)
                .optional();
    }

    public Optional<Payment> lock(UUID id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM payments WHERE id = :id FOR UPDATE")
                .param("id", id)
                .query(PaymentRepository::map)
                .optional();
    }

    boolean authorize(UUID id, UUID holdId) {
        return jdbc.sql("""
                        UPDATE payments
                        SET status = 'AUTHORIZED', hold_id = :holdId, updated_at = now()
                        WHERE id = :id AND status = 'NEW'
                        """)
                .param("id", id)
                .param("holdId", holdId)
                .update() == 1;
    }

    boolean capture(UUID id, PaymentStatus from, UUID ledgerTransactionId) {
        return jdbc.sql("""
                        UPDATE payments
                        SET status = 'CAPTURED', ledger_transaction_id = :transactionId, next_attempt_at = NULL,
                            updated_at = now()
                        WHERE id = :id AND status = :from
                        """)
                .param("id", id)
                .param("from", from.name())
                .param("transactionId", ledgerTransactionId)
                .update() == 1;
    }

    boolean fail(UUID id, String reason) {
        return jdbc.sql("""
                        UPDATE payments
                        SET status = 'FAILED', failure_reason = :reason, next_attempt_at = NULL, updated_at = now()
                        WHERE id = :id AND status = 'NEW'
                        """)
                .param("id", id)
                .param("reason", truncate(reason))
                .update() == 1;
    }

    boolean startCompensation(UUID id, String reason) {
        return jdbc.sql("""
                        UPDATE payments
                        SET status = 'COMPENSATING', failure_reason = :reason, updated_at = now()
                        WHERE id = :id AND status = 'AUTHORIZED'
                        """)
                .param("id", id)
                .param("reason", truncate(reason))
                .update() == 1;
    }

    boolean compensate(UUID id, PaymentStatus from) {
        return jdbc.sql("""
                        UPDATE payments
                        SET status = 'COMPENSATED', next_attempt_at = NULL, updated_at = now()
                        WHERE id = :id AND status = :from
                        """)
                .param("id", id)
                .param("from", from.name())
                .update() == 1;
    }

    void scheduleRetry(UUID id, PaymentStatus expected, double baseSeconds, double maxSeconds) {
        jdbc.sql("""
                        UPDATE payments
                        SET attempts = attempts + 1,
                            next_attempt_at = now() + make_interval(
                                secs => LEAST(:base * power(2, LEAST(attempts, 20)), :max)),
                            updated_at = now()
                        WHERE id = :id AND status = :status
                        """)
                .param("id", id)
                .param("status", expected.name())
                .param("base", baseSeconds)
                .param("max", maxSeconds)
                .update();
    }

    List<UUID> claimDue(int limit, double leaseSeconds) {
        return jdbc.sql("""
                        UPDATE payments
                        SET next_attempt_at = now() + make_interval(secs => :lease)
                        WHERE id IN (
                            SELECT id FROM payments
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

    public void changeRefundedAmount(UUID id, long delta) {
        jdbc.sql("UPDATE payments SET refunded_amount = refunded_amount + :delta, updated_at = now() WHERE id = :id")
                .param("id", id)
                .param("delta", delta)
                .update();
    }

    private static String truncate(String reason) {
        return reason == null || reason.length() <= 500 ? reason : reason.substring(0, 500);
    }

    private static Payment map(ResultSet rs, int row) throws SQLException {
        return new Payment(
                rs.getObject("id", UUID.class),
                rs.getObject("payer_account_id", UUID.class),
                rs.getObject("payee_account_id", UUID.class),
                rs.getLong("amount"),
                rs.getString("currency"),
                PaymentStatus.valueOf(rs.getString("status")),
                rs.getObject("hold_id", UUID.class),
                rs.getObject("ledger_transaction_id", UUID.class),
                rs.getLong("refunded_amount"),
                rs.getString("failure_reason"),
                rs.getString("actor_id"),
                Timestamps.fromDatabase(rs, "created_at"));
    }
}
