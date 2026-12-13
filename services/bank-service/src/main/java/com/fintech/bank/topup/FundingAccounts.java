package com.fintech.bank.topup;

import com.fintech.bank.account.AccountsClient;
import com.fintech.bank.common.Timestamps;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class FundingAccounts {

    private static final String ACTOR = "bank-service";

    private final JdbcClient jdbc;
    private final AccountsClient platform;

    FundingAccounts(JdbcClient jdbc, AccountsClient platform) {
        this.jdbc = jdbc;
        this.platform = platform;
    }

    UUID forCurrency(String currency) {
        return find(currency).orElseGet(() -> open(currency));
    }

    private UUID open(String currency) {
        UUID opened = platform.openSystemAccount("bank-funding-account-" + currency, ACTOR, currency).id();
        jdbc.sql("""
                        INSERT INTO funding_accounts (currency, account_id, created_at)
                        VALUES (:currency, :accountId, :createdAt)
                        ON CONFLICT (currency) DO NOTHING
                        """)
                .param("currency", currency)
                .param("accountId", opened)
                .param("createdAt", Timestamps.toDatabase(Timestamps.now()))
                .update();
        return find(currency).orElseThrow();
    }

    private Optional<UUID> find(String currency) {
        return jdbc.sql("SELECT account_id FROM funding_accounts WHERE currency = :currency")
                .param("currency", currency)
                .query(UUID.class)
                .optional();
    }
}
