package com.fintech.assistant.bank;

import java.util.List;

public record StatementSummary(String currency, List<TypeTotal> totals, List<CounterpartyTotal> topCounterparties) {

    public record TypeTotal(String type, String direction, long amount, long count) {
    }

    public record CounterpartyTotal(String type, String counterpartyName, long amount, long count) {
    }
}
