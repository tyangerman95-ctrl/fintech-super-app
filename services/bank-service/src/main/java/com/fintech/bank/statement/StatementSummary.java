package com.fintech.bank.statement;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record StatementSummary(UUID accountId, Instant from, Instant to, String currency, List<TypeTotal> totals,
        List<CounterpartyTotal> topCounterparties) {

    public record TypeTotal(StatementLineType type, String direction, long amount, long count) {
    }

    public record CounterpartyTotal(StatementLineType type, String counterpartyName, long amount, long count) {
    }
}
