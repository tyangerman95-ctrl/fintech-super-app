package com.fintech.accounts.hold;

import com.fintech.accounts.common.Audit;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class HoldRepository {

    private static final RowMapper<Hold> HOLD = (rs, rowNum) -> new Hold(
            rs.getObject("id", UUID.class),
            rs.getObject("account_id", UUID.class),
            rs.getLong("amount"),
            rs.getString("currency"),
            HoldStatus.valueOf(rs.getString("status")),
            rs.getObject("ledger_transaction_id", UUID.class));

    private final JdbcClient jdbc;

    public HoldRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(Hold hold, Audit audit) {
        jdbc.sql("""
                        INSERT INTO holds (id, account_id, amount, currency, status, request_id, actor_id)
                        VALUES (:id, :accountId, :amount, :currency, :status, :requestId, :actorId)
                        """)
                .param("id", hold.id())
                .param("accountId", hold.accountId())
                .param("amount", hold.amount())
                .param("currency", hold.currency())
                .param("status", hold.status().name())
                .param("requestId", audit.requestId())
                .param("actorId", audit.actorId())
                .update();
    }

    public Optional<Hold> findById(UUID id) {
        return jdbc.sql("""
                        SELECT h.id, h.account_id, h.amount, h.currency, h.status, t.id AS ledger_transaction_id
                        FROM holds h
                        LEFT JOIN ledger_transactions t ON t.hold_id = h.id
                        WHERE h.id = :id
                        """)
                .param("id", id)
                .query(HOLD)
                .optional();
    }

    public Optional<Hold> lock(UUID id) {
        return jdbc.sql("""
                        SELECT id, account_id, amount, currency, status, NULL::uuid AS ledger_transaction_id
                        FROM holds
                        WHERE id = :id
                        FOR UPDATE
                        """)
                .param("id", id)
                .query(HOLD)
                .optional();
    }

    public void updateStatus(UUID id, HoldStatus status) {
        jdbc.sql("UPDATE holds SET status = :status, updated_at = now() WHERE id = :id")
                .param("id", id)
                .param("status", status.name())
                .update();
    }
}
