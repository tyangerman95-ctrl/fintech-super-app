package com.fintech.marketplace.seller;

import com.fintech.marketplace.common.Timestamps;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
public class SettlementAccounts {

    private static final String ACTOR = "marketplace-service";

    private final JdbcClient jdbc;
    private final AccountsClient accounts;

    SettlementAccounts(JdbcClient jdbc, AccountsClient accounts) {
        this.jdbc = jdbc;
        this.accounts = accounts;
    }

    public UUID forCurrency(String currency) {
        return find(currency).orElseThrow(
                () -> new IllegalStateException("No settlement account for currency " + currency));
    }

    void ensureOpened(String currency) {
        if (find(currency).isPresent()) {
            return;
        }
        UUID opened = accounts.open("marketplace-settlement-" + currency, ACTOR, PlatformAccount.SYSTEM, currency)
                .id();
        jdbc.sql("""
                        INSERT INTO settlement_accounts (currency, account_id, created_at)
                        VALUES (:currency, :accountId, :createdAt)
                        ON CONFLICT (currency) DO NOTHING
                        """)
                .param("currency", currency)
                .param("accountId", opened)
                .param("createdAt", Timestamps.toDatabase(Timestamps.now()))
                .update();
    }

    private Optional<UUID> find(String currency) {
        return jdbc.sql("SELECT account_id FROM settlement_accounts WHERE currency = :currency")
                .param("currency", currency)
                .query(UUID.class)
                .optional();
    }
}
