package com.fintech.assistant.bank;

import java.util.List;

public record StatementSummary(String currency, List<TypeTotal> totals, List<CounterpartyTotal> topCounterparties) {

    public StatementSummary onlyWith(String counterpartyName) {
        return new StatementSummary(currency, totals, topCounterparties.stream()
                .filter(total -> counterpartyName.equals(total.counterpartyName()))
                .toList());
    }

    public record TypeTotal(String type, String direction, long amount, long count) {
    }

    public record CounterpartyTotal(String type, String counterpartyName, long amount, long count) {
    }
}
