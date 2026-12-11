package com.fintech.accounts.account;

import com.fintech.accounts.common.Audit;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class AccountRepository {

    private static final RowMapper<Account> ACCOUNT = (rs, rowNum) -> new Account(
            rs.getObject("id", UUID.class),
            AccountType.valueOf(rs.getString("type")),
            rs.getString("currency"),
            rs.getLong("balance"),
            rs.getLong("held_amount"));

    private final JdbcClient jdbc;

    public AccountRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(Account account, Audit audit) {
        jdbc.sql("""
                        INSERT INTO accounts (id, type, currency, balance, held_amount, request_id, actor_id)
                        VALUES (:id, :type, :currency, :balance, :heldAmount, :requestId, :actorId)
                        """)
                .param("id", account.id())
                .param("type", account.type().name())
                .param("currency", account.currency())
                .param("balance", account.balance())
                .param("heldAmount", account.heldAmount())
                .param("requestId", audit.requestId())
                .param("actorId", audit.actorId())
                .update();
    }

    public Optional<Account> findById(UUID id) {
        return jdbc.sql("SELECT id, type, currency, balance, held_amount FROM accounts WHERE id = :id")
                .param("id", id)
                .query(ACCOUNT)
                .optional();
    }

    public Map<UUID, Account> lockInIdOrder(Collection<UUID> ids) {
        Map<UUID, Account> locked = new LinkedHashMap<>();
        jdbc.sql("""
                        SELECT id, type, currency, balance, held_amount
                        FROM accounts
                        WHERE id IN (:ids)
                        ORDER BY id
                        FOR UPDATE
                        """)
                .param("ids", ids)
                .query(ACCOUNT)
                .list()
                .forEach(account -> locked.put(account.id(), account));
        return locked;
    }

    public void changeBalances(UUID id, long balanceDelta, long heldDelta) {
        jdbc.sql("""
                        UPDATE accounts
                        SET balance = balance + :balanceDelta,
                            held_amount = held_amount + :heldDelta,
                            updated_at = now()
                        WHERE id = :id
                        """)
                .param("id", id)
                .param("balanceDelta", balanceDelta)
                .param("heldDelta", heldDelta)
                .update();
    }
}
