package com.fintech.accounts.account;

import java.util.UUID;

public record Account(UUID id, AccountType type, String currency, long balance, long heldAmount) {

    public long availableBalance() {
        return balance - heldAmount;
    }

    public void requireCurrency(String expected) {
        if (!currency.equals(expected)) {
            throw new CurrencyMismatchException(id, currency, expected);
        }
    }

    public void requireCanSpend(long amount) {
        if (type == AccountType.CUSTOMER && availableBalance() < amount) {
            throw new InsufficientFundsException(id);
        }
    }
}
