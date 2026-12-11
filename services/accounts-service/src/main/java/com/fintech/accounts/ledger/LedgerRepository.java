package com.fintech.accounts.ledger;

import com.fintech.accounts.common.Audit;
import com.fintech.accounts.common.Timestamps;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class LedgerRepository {

    private static final RowMapper<EntryResponse> ENTRY = (rs, rowNum) -> new EntryResponse(
            rs.getObject("id", UUID.class),
            rs.getObject("transaction_id", UUID.class),
            EntryDirection.valueOf(rs.getString("direction")),
            rs.getLong("amount"),
            rs.getString("currency"),
            Timestamps.fromDatabase(rs, "created_at"));

    private final JdbcClient jdbc;

    public LedgerRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void insertTransaction(UUID id, UUID holdId, Instant createdAt, Audit audit) {
        jdbc.sql("""
                        INSERT INTO ledger_transactions (id, hold_id, created_at, request_id, actor_id)
                        VALUES (:id, :holdId, :createdAt, :requestId, :actorId)
                        """)
                .param("id", id)
                .param("holdId", holdId)
                .param("createdAt", Timestamps.toDatabase(createdAt))
                .param("requestId", audit.requestId())
                .param("actorId", audit.actorId())
                .update();
    }

    public void insertEntry(UUID id, UUID transactionId, UUID accountId, EntryDirection direction,
            long amount, String currency, Instant createdAt) {
        jdbc.sql("""
                        INSERT INTO entries (id, transaction_id, account_id, direction, amount, currency, created_at)
                        VALUES (:id, :transactionId, :accountId, :direction, :amount, :currency, :createdAt)
                        """)
                .param("id", id)
                .param("transactionId", transactionId)
                .param("accountId", accountId)
                .param("direction", direction.name())
                .param("amount", amount)
                .param("currency", currency)
                .param("createdAt", Timestamps.toDatabase(createdAt))
                .update();
    }

    public List<EntryResponse> findEntries(UUID accountId, UUID before, int limit) {
        return jdbc.sql("""
                        SELECT id, transaction_id, direction, amount, currency, created_at
                        FROM entries
                        WHERE account_id = :accountId
                          AND (CAST(:before AS uuid) IS NULL OR id < CAST(:before AS uuid))
                        ORDER BY id DESC
                        LIMIT :limit
                        """)
                .param("accountId", accountId)
                .param("before", before)
                .param("limit", limit)
                .query(ENTRY)
                .list();
    }
}
