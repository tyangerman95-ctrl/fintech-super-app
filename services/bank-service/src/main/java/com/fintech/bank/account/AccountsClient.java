package com.fintech.bank.account;

import com.fintech.bank.common.RemoteCalls;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class AccountsClient {

    static final String DEPENDENCY = "accounts";

    private final AccountsApi api;
    private final RemoteCalls remote;

    AccountsClient(AccountsApi api, RemoteCalls remote) {
        this.api = api;
        this.remote = remote;
    }

    public PlatformAccount openCustomerAccount(String idempotencyKey, String actorId, String currency) {
        return open(idempotencyKey, actorId, "CUSTOMER", currency);
    }

    public PlatformAccount openSystemAccount(String idempotencyKey, String actorId, String currency) {
        return open(idempotencyKey, actorId, "SYSTEM", currency);
    }

    public PlatformAccount get(UUID id) {
        return remote.call(DEPENDENCY, () -> api.getAccount(id));
    }

    public PlatformLedgerTransaction move(String idempotencyKey, String actorId, UUID debitAccountId,
            UUID creditAccountId, long amount, String currency) {
        return remote.call(DEPENDENCY, () -> api.postLedgerTransaction(idempotencyKey, actorId,
                new AccountsApi.LedgerTransactionBody(debitAccountId, creditAccountId, amount, currency)));
    }

    private PlatformAccount open(String idempotencyKey, String actorId, String type, String currency) {
        return remote.call(DEPENDENCY, () -> api.openAccount(idempotencyKey, actorId,
                new AccountsApi.OpenAccountBody(type, currency)));
    }
}
