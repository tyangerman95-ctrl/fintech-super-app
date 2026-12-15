package com.fintech.bank.transfer;

import com.fintech.bank.common.Audit;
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
class TransferRepository {

    private static final String COLUMNS = """
            id, client_id, from_account_id, to_account_id, recipient_client_id, amount, currency, payment_id, created_at
            """;

    private static final RowMapper<Transfer> TRANSFER = (rs, rowNum) -> new Transfer(
            rs.getObject("id", UUID.class),
            rs.getObject("client_id", UUID.class),
            rs.getObject("from_account_id", UUID.class),
            rs.getObject("to_account_id", UUID.class),
            rs.getObject("recipient_client_id", UUID.class),
            rs.getLong("amount"),
            rs.getString("currency"),
            rs.getObject("payment_id", UUID.class),
            Timestamps.fromDatabase(rs, "created_at"));

    private static final RowMapper<AwaitingTransfer> AWAITING = (rs, rowNum) -> new AwaitingTransfer(
            TRANSFER.mapRow(rs, rowNum),
            rs.getString("idempotency_key"),
            rs.getString("actor_id"),
            rs.getInt("recovery_attempts"));

    private final JdbcClient jdbc;

    TransferRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void insertAwaitingPayment(Transfer transfer, String idempotencyKey, Instant recoverAfter, Audit audit) {
        jdbc.sql("""
                        INSERT INTO transfers (id, client_id, from_account_id, to_account_id, recipient_client_id,
                                               amount, currency, created_at, idempotency_key, next_recovery_at,
                                               request_id, actor_id)
                        VALUES (:id, :clientId, :fromAccountId, :toAccountId, :recipientClientId,
                                :amount, :currency, :createdAt, :idempotencyKey, :recoverAfter,
                                :requestId, :actorId)
                        """)
                .param("id", transfer.id())
                .param("clientId", transfer.clientId())
                .param("fromAccountId", transfer.fromAccountId())
                .param("toAccountId", transfer.toAccountId())
                .param("recipientClientId", transfer.recipientClientId())
                .param("amount", transfer.amount())
                .param("currency", transfer.currency())
                .param("createdAt", Timestamps.toDatabase(transfer.createdAt()))
                .param("idempotencyKey", idempotencyKey)
                .param("recoverAfter", Timestamps.toDatabase(recoverAfter))
                .param("requestId", audit.requestId())
                .param("actorId", audit.actorId())
                .update();
    }

    Optional<Transfer> lockByIdempotencyKey(String idempotencyKey) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM transfers WHERE idempotency_key = :key FOR UPDATE")
                .param("key", idempotencyKey)
                .query(TRANSFER)
                .optional();
    }

    void scheduleRecovery(UUID id, Instant recoverAfter) {
        jdbc.sql("UPDATE transfers SET next_recovery_at = :recoverAfter WHERE id = :id AND payment_id IS NULL")
                .param("id", id)
                .param("recoverAfter", Timestamps.toDatabase(recoverAfter))
                .update();
    }

    boolean attachPayment(UUID id, UUID paymentId) {
        return jdbc.sql("""
                        UPDATE transfers
                        SET payment_id = :paymentId, next_recovery_at = NULL
                        WHERE id = :id AND (payment_id IS NULL OR payment_id = :paymentId)
                        """)
                .param("id", id)
                .param("paymentId", paymentId)
                .update() == 1;
    }

    void deleteAwaitingPayment(UUID id) {
        jdbc.sql("DELETE FROM transfers WHERE id = :id AND payment_id IS NULL")
                .param("id", id)
                .update();
    }

    List<AwaitingTransfer> claimDueForRecovery(Instant now, int limit, Duration lease) {
        return jdbc.sql("""
                        WITH due AS (
                            SELECT id
                            FROM transfers
                            WHERE payment_id IS NULL AND next_recovery_at <= :now
                            ORDER BY next_recovery_at
                            LIMIT :limit
                            FOR UPDATE SKIP LOCKED
                        )
                        UPDATE transfers t
                        SET recovery_attempts = t.recovery_attempts + 1, next_recovery_at = :leaseUntil
                        FROM due
                        WHERE t.id = due.id
                        RETURNING t.id, t.client_id, t.from_account_id, t.to_account_id, t.recipient_client_id,
                                  t.amount, t.currency, t.payment_id, t.created_at, t.idempotency_key, t.actor_id,
                                  t.recovery_attempts
                        """)
                .param("now", Timestamps.toDatabase(now))
                .param("limit", limit)
                .param("leaseUntil", Timestamps.toDatabase(now.plus(lease)))
                .query(AWAITING)
                .list();
    }

    void parkForAttention(UUID id) {
        jdbc.sql("UPDATE transfers SET next_recovery_at = NULL WHERE id = :id AND payment_id IS NULL")
                .param("id", id)
                .update();
    }

    long countAwaitingPayment(boolean parked) {
        return jdbc.sql("""
                        SELECT count(*)
                        FROM transfers
                        WHERE payment_id IS NULL AND (next_recovery_at IS NULL) = :parked
                        """)
                .param("parked", parked)
                .query(Long.class)
                .single();
    }

    Optional<Transfer> findByPaymentId(UUID paymentId) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM transfers WHERE payment_id = :paymentId")
                .param("paymentId", paymentId)
                .query(TRANSFER)
                .optional();
    }

    Optional<Transfer> findOwned(UUID clientId, UUID id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM transfers WHERE id = :id AND client_id = :clientId")
                .param("id", id)
                .param("clientId", clientId)
                .query(TRANSFER)
                .optional();
    }
}
