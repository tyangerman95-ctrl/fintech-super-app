package com.fintech.assistant.bank;

import com.fintech.assistant.access.UserAccess;
import com.fintech.assistant.common.DependencyRejectedException;
import com.fintech.assistant.common.RemoteCalls;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class BankClient {

    static final String SERVICE = "bank-service";
    private static final int LARGEST = 5;
    private static final int EVERYBODY = 1000;
    private static final String NOT_A_CLIENT_YET = "ONBOARDING_REQUIRED";

    private final BankApi api;
    private final RemoteCalls remote;

    BankClient(BankApi api, RemoteCalls remote) {
        this.api = api;
        this.remote = remote;
    }

    public List<BankAccount> accounts(UserAccess user) {
        try {
            return remote.call(SERVICE, () -> api.accounts(user.authorizationFor(SERVICE)));
        } catch (DependencyRejectedException e) {
            if (e.hasCode(NOT_A_CLIENT_YET)) {
                return List.of();
            }
            throw e;
        }
    }

    public List<StatementLine> lastOperations(UserAccess user, UUID accountId, int limit) {
        return remote.call(SERVICE, () -> api.statement(user.authorizationFor(SERVICE), accountId, limit)).lines();
    }

    public StatementSummary summary(UserAccess user, UUID accountId, Instant from, Instant to) {
        return summary(user, accountId, from, to, LARGEST);
    }

    public StatementSummary summaryWithEverybody(UserAccess user, UUID accountId, Instant from, Instant to) {
        return summary(user, accountId, from, to, EVERYBODY);
    }

    private StatementSummary summary(UserAccess user, UUID accountId, Instant from, Instant to, int counterparties) {
        return remote.call(SERVICE,
                () -> api.summary(user.authorizationFor(SERVICE), accountId, from, to, counterparties));
    }
}
