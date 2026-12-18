package com.fintech.assistant.tools;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MoneyAmountTest {

    @Test
    void writesMoneyLikeTheApp() {
        assertThat(MoneyAmount.of(28_063_900, "KZT")).isEqualTo("280 639 ₸");
        assertThat(MoneyAmount.of(123_456_750, "USD")).isEqualTo("1 234 567,50 $");
        assertThat(MoneyAmount.of(5, "EUR")).isEqualTo("0,05 €");
        assertThat(MoneyAmount.of(0, "KZT")).isEqualTo("0 ₸");
        assertThat(MoneyAmount.of(-150_000, "KZT")).isEqualTo("-1 500 ₸");
        assertThat(MoneyAmount.of(1_500, "JPY")).isEqualTo("1 500 JPY");
    }
}
