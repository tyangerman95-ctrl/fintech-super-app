package com.fintech.bank.topup;

import com.fintech.bank.account.AccountService;
import com.fintech.bank.account.AccountsClient;
import com.fintech.bank.account.BankAccount;
import com.fintech.bank.client.Client;
import com.fintech.bank.common.Audit;
import com.fintech.bank.common.Ids;
import com.fintech.bank.common.Timestamps;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class TopUpService {

    private final AccountService accounts;
    private final AccountsClient platform;
    private final FundingAccounts funding;
    private final JdbcClient jdbc;

    TopUpService(AccountService accounts, AccountsClient platform, FundingAccounts funding, JdbcClient jdbc) {
        this.accounts = accounts;
        this.platform = platform;
        this.funding = funding;
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    TopUpResponse topUp(Client client, UUID accountId, TopUpRequest request, String scopedKey, Audit audit) {
        BankAccount account = accounts.requireOwned(client, accountId);
        UUID fundingAccount = funding.forCurrency(account.currency());
        UUID transactionId = platform.move("bank-top-up-" + scopedKey, audit.actorId(), fundingAccount,
                account.id(), request.amount(), account.currency()).id();
        TopUpResponse topUp = new TopUpResponse(Ids.newId(), account.id(), request.amount(), account.currency(),
                transactionId, Timestamps.now());
        jdbc.sql("""
                        INSERT INTO top_ups (id, account_id, amount, currency, ledger_transaction_id, created_at,
                                             request_id, actor_id)
                        VALUES (:id, :accountId, :amount, :currency, :transactionId, :createdAt, :requestId, :actorId)
                        """)
                .param("id", topUp.id())
                .param("accountId", topUp.accountId())
                .param("amount", topUp.amount())
                .param("currency", topUp.currency())
                .param("transactionId", topUp.ledgerTransactionId())
                .param("createdAt", Timestamps.toDatabase(topUp.createdAt()))
                .param("requestId", audit.requestId())
                .param("actorId", audit.actorId())
                .update();
        return topUp;
    }
}
