package com.fintech.assistant.tools;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Currency;
import java.util.Locale;
import java.util.Map;

record MoneyFormat(Locale language) {

    private static final Map<String, String> SYMBOLS = Map.of("KZT", "₸", "USD", "$", "EUR", "€");

    String of(long minorUnits, String currency) {
        int digits = Currency.getInstance(currency).getDefaultFractionDigits();
        BigDecimal amount = BigDecimal.valueOf(minorUnits, digits);
        boolean whole = amount.stripTrailingZeros().scale() <= 0;
        String symbol = SYMBOLS.getOrDefault(currency, currency);
        String number = format(whole ? 0 : digits).format(amount.abs());
        String sign = amount.signum() < 0 ? "-" : "";
        return sign + (isEnglish() ? symbol + number : number + " " + symbol);
    }

    private boolean isEnglish() {
        return Locale.ENGLISH.getLanguage().equals(language.getLanguage());
    }

    private DecimalFormat format(int digits) {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.ROOT);
        symbols.setGroupingSeparator(isEnglish() ? ',' : ' ');
        symbols.setDecimalSeparator(isEnglish() ? '.' : ',');
        DecimalFormat format = new DecimalFormat("#,##0", symbols);
        format.setMinimumFractionDigits(digits);
        format.setMaximumFractionDigits(digits);
        return format;
    }
}
