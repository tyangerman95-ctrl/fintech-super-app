package com.fintech.notification.template;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Currency;
import java.util.Locale;
import java.util.Map;

final class MoneyFormat {

    private static final Map<String, String> SYMBOLS = Map.of("KZT", "₸", "USD", "$", "EUR", "€", "RUB", "₽");

    private MoneyFormat() {
    }

    static String format(Money money, Locale locale) {
        Currency currency = Currency.getInstance(money.currency());
        BigDecimal amount = BigDecimal.valueOf(money.value(), currency.getDefaultFractionDigits());
        NumberFormat number = NumberFormat.getNumberInstance(locale);
        boolean whole = amount.stripTrailingZeros().scale() <= 0;
        number.setMinimumFractionDigits(whole ? 0 : currency.getDefaultFractionDigits());
        number.setMaximumFractionDigits(currency.getDefaultFractionDigits());
        return number.format(amount) + " " + SYMBOLS.getOrDefault(money.currency(), money.currency());
    }
}
