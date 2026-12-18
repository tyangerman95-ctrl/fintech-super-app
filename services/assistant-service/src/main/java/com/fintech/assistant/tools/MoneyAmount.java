package com.fintech.assistant.tools;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Currency;
import java.util.Locale;
import java.util.Map;

final class MoneyAmount {

    private static final Map<String, String> SYMBOLS = Map.of("KZT", "₸", "USD", "$", "EUR", "€");

    private MoneyAmount() {
    }

    static String of(long minorUnits, String currency) {
        int digits = Currency.getInstance(currency).getDefaultFractionDigits();
        BigDecimal amount = BigDecimal.valueOf(minorUnits, digits);
        boolean whole = amount.stripTrailingZeros().scale() <= 0;
        return format(whole ? 0 : digits).format(amount) + " " + SYMBOLS.getOrDefault(currency, currency);
    }

    private static DecimalFormat format(int digits) {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.ROOT);
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        DecimalFormat format = new DecimalFormat("#,##0", symbols);
        format.setMinimumFractionDigits(digits);
        format.setMaximumFractionDigits(digits);
        return format;
    }
}
