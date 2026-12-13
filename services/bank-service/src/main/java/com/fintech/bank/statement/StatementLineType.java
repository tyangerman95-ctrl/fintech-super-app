package com.fintech.bank.statement;

public enum StatementLineType {
    TRANSFER_OUT("Transfer to "),
    TRANSFER_IN("Transfer from "),
    TOP_UP("Top-up"),
    PAYMENT("Payment"),
    INCOMING_PAYMENT("Incoming payment");

    private final String label;

    StatementLineType(String label) {
        this.label = label;
    }

    static StatementLineType of(String direction, boolean clientCounterparty, boolean fundingCounterparty) {
        boolean credit = "CREDIT".equals(direction);
        if (clientCounterparty) {
            return credit ? TRANSFER_IN : TRANSFER_OUT;
        }
        if (fundingCounterparty && credit) {
            return TOP_UP;
        }
        return credit ? INCOMING_PAYMENT : PAYMENT;
    }

    String describe(String counterpartyName) {
        return counterpartyName == null ? label : label + counterpartyName;
    }
}
