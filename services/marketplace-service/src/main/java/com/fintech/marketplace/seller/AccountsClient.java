package com.fintech.marketplace.seller;

import com.fintech.marketplace.common.RemoteCalls;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class AccountsClient {

    static final String DEPENDENCY = "accounts";

    private final AccountsApi api;
    private final RemoteCalls remote;

    AccountsClient(AccountsApi api, RemoteCalls remote) {
        this.api = api;
        this.remote = remote;
    }

    PlatformAccount get(UUID id) {
        return remote.call(DEPENDENCY, () -> api.getAccount(id));
    }

    PlatformAccount open(String idempotencyKey, String actorId, String type, String currency) {
        return remote.call(DEPENDENCY,
                () -> api.openAccount(idempotencyKey, actorId, new AccountsApi.OpenAccountBody(type, currency)));
    }
}
