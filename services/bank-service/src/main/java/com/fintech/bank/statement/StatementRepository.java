package com.fintech.bank.statement;

import com.fintech.bank.client.Client;
import com.fintech.bank.common.ReadDataSourceConfiguration;
import com.fintech.bank.common.Timestamps;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class StatementRepository {

    private static final RowMapper<StatementLineResponse> LINE = (rs, rowNum) -> {
        String direction = rs.getString("direction");
        String firstName = rs.getString("first_name");
        String counterpartyName = firstName == null ? null : Client.displayName(firstName, rs.getString("last_name"));
        StatementLineType type = StatementLineType.of(direction, firstName != null,
                rs.getBoolean("funding_counterparty"));
        return new StatementLineResponse(
                rs.getObject("entry_id", UUID.class),
                type,
                direction,
                rs.getLong("amount"),
                rs.getString("currency"),
                counterpartyName,
                type.describe(counterpartyName),
                Timestamps.fromDatabase(rs, "posted_at"));
    };

    private final JdbcClient jdbc;

    StatementRepository(@Qualifier(ReadDataSourceConfiguration.READ) JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    boolean isOwnedBy(UUID accountId, String userId) {
        return jdbc.sql("""
                        SELECT EXISTS (
                            SELECT 1
                            FROM bank_accounts a
                            JOIN clients c ON c.id = a.client_id
                            WHERE a.id = :accountId AND c.user_id = :userId)
                        """)
                .param("accountId", accountId)
                .param("userId", userId)
                .query(Boolean.class)
                .single();
    }

    List<StatementLineResponse> findLines(UUID accountId, UUID before, int limit) {
        return jdbc.sql("""
                        SELECT l.entry_id, l.direction, l.amount, l.currency, l.posted_at,
                               c.first_name, c.last_name,
                               f.account_id IS NOT NULL AS funding_counterparty
                        FROM statement_lines l
                        LEFT JOIN bank_accounts a ON a.id = l.counterparty_account_id
                        LEFT JOIN clients c ON c.id = a.client_id
                        LEFT JOIN funding_accounts f ON f.account_id = l.counterparty_account_id
                        WHERE l.account_id = :accountId
                          AND (CAST(:before AS uuid) IS NULL OR l.entry_id < CAST(:before AS uuid))
                        ORDER BY l.entry_id DESC
                        LIMIT :limit
                        """)
                .param("accountId", accountId)
                .param("before", before)
                .param("limit", limit)
                .query(LINE)
                .list();
    }
}
