package com.fintech.assistant.tools;

import java.math.BigDecimal;
import java.util.Currency;

final class MoneyAmount {

    private MoneyAmount() {
    }

    static String of(long minorUnits, String currency) {
        int digits = Currency.getInstance(currency).getDefaultFractionDigits();
        return BigDecimal.valueOf(minorUnits, digits).toPlainString() + " " + currency;
    }
}
