package com.fintech.bank.statement;

import com.fintech.bank.client.Client;
import com.fintech.bank.common.ReadDataSourceConfiguration;
import com.fintech.bank.common.Timestamps;
import java.time.Instant;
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

    String currencyOf(UUID accountId) {
        return jdbc.sql("SELECT currency FROM bank_accounts WHERE id = :accountId")
                .param("accountId", accountId)
                .query(String.class)
                .single();
    }

    List<StatementSummary.TypeTotal> totalsByType(UUID accountId, Instant from, Instant to) {
        return jdbc.sql("""
                        SELECT l.direction,
                               a.id IS NOT NULL AS client_counterparty,
                               f.account_id IS NOT NULL AND l.direction = 'CREDIT' AS top_up,
                               sum(l.amount) AS amount, count(*) AS lines
                        FROM statement_lines l
                        LEFT JOIN bank_accounts a ON a.id = l.counterparty_account_id
                        LEFT JOIN funding_accounts f ON f.account_id = l.counterparty_account_id
                        WHERE l.account_id = :accountId AND l.posted_at >= :from AND l.posted_at < :to
                        GROUP BY 1, 2, 3
                        ORDER BY amount DESC, 1, 2, 3
                        """)
                .param("accountId", accountId)
                .param("from", Timestamps.toDatabase(from))
                .param("to", Timestamps.toDatabase(to))
                .query((rs, rowNum) -> new StatementSummary.TypeTotal(
                        StatementLineType.of(rs.getString("direction"), rs.getBoolean("client_counterparty"),
                                rs.getBoolean("top_up")),
                        rs.getString("direction"), rs.getLong("amount"), rs.getLong("lines")))
                .list();
    }

    List<StatementSummary.CounterpartyTotal> topCounterparties(UUID accountId, Instant from, Instant to,
            int perDirection) {
        return jdbc.sql("""
                        SELECT direction, first_name, last_name, amount, lines
                        FROM (
                            SELECT l.direction, c.id, c.first_name, c.last_name,
                                   sum(l.amount) AS amount, count(*) AS lines,
                                   row_number() OVER (PARTITION BY l.direction
                                                      ORDER BY sum(l.amount) DESC, c.id) AS place
                            FROM statement_lines l
                            JOIN bank_accounts a ON a.id = l.counterparty_account_id
                            JOIN clients c ON c.id = a.client_id
                            WHERE l.account_id = :accountId AND l.posted_at >= :from AND l.posted_at < :to
                            GROUP BY l.direction, c.id) totals
                        WHERE place <= :perDirection
                        ORDER BY direction DESC, place
                        """)
                .param("accountId", accountId)
                .param("from", Timestamps.toDatabase(from))
                .param("to", Timestamps.toDatabase(to))
                .param("perDirection", perDirection)
                .query((rs, rowNum) -> new StatementSummary.CounterpartyTotal(
                        StatementLineType.of(rs.getString("direction"), true, false),
                        Client.displayName(rs.getString("first_name"), rs.getString("last_name")),
                        rs.getLong("amount"), rs.getLong("lines")))
                .list();
    }
}
