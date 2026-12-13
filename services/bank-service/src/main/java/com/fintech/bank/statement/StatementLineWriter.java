package com.fintech.bank.statement;

import com.fintech.bank.common.Timestamps;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class StatementLineWriter {

    private final JdbcClient jdbc;

    StatementLineWriter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void record(EntryPosted entry) {
        jdbc.sql("""
                        INSERT INTO statement_lines (entry_id, account_id, counterparty_account_id,
                                                     ledger_transaction_id, direction, amount, currency, posted_at)
                        SELECT :entryId, :accountId, :counterpartyAccountId, :ledgerTransactionId, :direction,
                               :amount, :currency, :postedAt
                        WHERE EXISTS (SELECT 1 FROM bank_accounts WHERE id = :accountId)
                        ON CONFLICT (entry_id) DO NOTHING
                        """)
                .param("entryId", entry.entryId())
                .param("accountId", entry.accountId())
                .param("counterpartyAccountId", entry.counterpartyAccountId())
                .param("ledgerTransactionId", entry.ledgerTransactionId())
                .param("direction", entry.direction())
                .param("amount", entry.amount())
                .param("currency", entry.currency())
                .param("postedAt", Timestamps.toDatabase(entry.postedAt()))
                .update();
    }
}
