package com.fintech.assistant.tools;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MoneyFormatTest {

    @ParameterizedTest
    @ValueSource(strings = {"ru", "kk"})
    void writesMoneyLikeTheAppInRussianAndKazakh(String language) {
        MoneyFormat money = new MoneyFormat(Locale.of(language));

        assertThat(money.of(28_063_900, "KZT")).isEqualTo("280 639 ₸");
        assertThat(money.of(123_456_750, "USD")).isEqualTo("1 234 567,50 $");
        assertThat(money.of(5, "EUR")).isEqualTo("0,05 €");
        assertThat(money.of(0, "KZT")).isEqualTo("0 ₸");
        assertThat(money.of(-150_000, "KZT")).isEqualTo("-1 500 ₸");
        assertThat(money.of(1_500, "JPY")).isEqualTo("1 500 JPY");
    }

    @Test
    void writesMoneyLikeTheAppInEnglish() {
        MoneyFormat money = new MoneyFormat(Locale.ENGLISH);

        assertThat(money.of(28_063_900, "KZT")).isEqualTo("₸280,639");
        assertThat(money.of(123_456_750, "USD")).isEqualTo("$1,234,567.50");
        assertThat(money.of(-150_000, "KZT")).isEqualTo("-₸1,500");
    }
}
