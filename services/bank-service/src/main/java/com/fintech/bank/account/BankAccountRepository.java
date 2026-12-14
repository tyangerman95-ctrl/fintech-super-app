package com.fintech.bank.account;

import com.fintech.bank.common.Audit;
import com.fintech.bank.common.Timestamps;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class BankAccountRepository {

    private static final RowMapper<BankAccount> ACCOUNT = (rs, rowNum) -> new BankAccount(
            rs.getObject("id", UUID.class),
            rs.getObject("client_id", UUID.class),
            rs.getString("currency"),
            Timestamps.fromDatabase(rs, "opened_at"));

    private final JdbcClient jdbc;

    BankAccountRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void insert(BankAccount account, Audit audit) {
        jdbc.sql("""
                        INSERT INTO bank_accounts (id, client_id, currency, opened_at, request_id, actor_id)
                        VALUES (:id, :clientId, :currency, :openedAt, :requestId, :actorId)
                        """)
                .param("id", account.id())
                .param("clientId", account.clientId())
                .param("currency", account.currency())
                .param("openedAt", Timestamps.toDatabase(account.openedAt()))
                .param("requestId", audit.requestId())
                .param("actorId", audit.actorId())
                .update();
    }

    List<BankAccount> findByClient(UUID clientId) {
        return jdbc.sql("""
                        SELECT id, client_id, currency, opened_at
                        FROM bank_accounts
                        WHERE client_id = :clientId
                        ORDER BY opened_at, id
                        """)
                .param("clientId", clientId)
                .query(ACCOUNT)
                .list();
    }

    Optional<BankAccount> findOwned(UUID clientId, UUID id) {
        return jdbc.sql("""
                        SELECT id, client_id, currency, opened_at
                        FROM bank_accounts
                        WHERE id = :id AND client_id = :clientId
                        """)
                .param("id", id)
                .param("clientId", clientId)
                .query(ACCOUNT)
                .optional();
    }

    public boolean exists(UUID id) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM bank_accounts WHERE id = :id)")
                .param("id", id)
                .query(Boolean.class)
                .single();
    }

    public Optional<BankAccount> findPrimary(UUID clientId, String currency) {
        return jdbc.sql("""
                        SELECT id, client_id, currency, opened_at
                        FROM bank_accounts
                        WHERE client_id = :clientId AND currency = :currency
                        ORDER BY opened_at, id
                        LIMIT 1
                        """)
                .param("clientId", clientId)
                .param("currency", currency)
                .query(ACCOUNT)
                .optional();
    }
}
