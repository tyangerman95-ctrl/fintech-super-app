package com.fintech.assistant.tools;

import com.fintech.assistant.access.UserAccess;
import com.fintech.assistant.bank.BankClient;
import com.fintech.assistant.bank.StatementSummary.CounterpartyTotal;
import com.fintech.assistant.common.DependencyRejectedException;
import com.fintech.assistant.common.DependencyUnavailableException;
import com.fintech.assistant.common.Timestamps;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ClientPeople {

    private static final Logger log = LoggerFactory.getLogger(ClientPeople.class);

    private final BankClient bank;
    private final Duration remembered;

    ClientPeople(BankClient bank, @Value("${assistant.people-remembered}") Duration remembered) {
        this.bank = bank;
        this.remembered = remembered;
    }

    public List<String> namesKnownTo(UserAccess user) {
        Instant now = Timestamps.now();
        try {
            return bank.accounts(user).stream()
                    .flatMap(account -> bank.summaryWithEverybody(user, account.id(), now.minus(remembered), now)
                            .topCounterparties().stream())
                    .map(CounterpartyTotal::counterpartyName)
                    .distinct()
                    .toList();
        } catch (DependencyUnavailableException | DependencyRejectedException e) {
            log.warn("People of the client are unknown, names in the question stay as they are: {}", e.getMessage());
            return List.of();
        }
    }
}
