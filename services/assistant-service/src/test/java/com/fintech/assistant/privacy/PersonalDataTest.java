package com.fintech.assistant.privacy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PersonalDataTest {

    @ParameterizedTest
    @CsvSource({
            "+77771234567,phone-1",
            "87771234567,phone-1",
            "7771234567,phone-1",
            "+7 (777) 123-45-67,phone-1",
            "8 701 123 45 67,phone-1",
            "4400123456789012,card-1",
            "4400-1234-5678-9012,card-1",
            "900101300123,iin-1",
            "KZ86125KZT5004100100,iban-1",
            "kz86 125K ZT50 0410 0100,iban-1",
            "a.b+c@mail.example.kz,email-1"
    })
    void hidesPersonalData(String value, String alias) {
        Aliases aliases = new Aliases();

        String masked = PersonalData.mask("Кто это: " + value + "?", aliases);

        assertThat(masked).isEqualTo("Кто это: " + alias + "?");
        assertThat(Aliases.reveal(masked, aliases.values())).isEqualTo("Кто это: " + value + "?");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Хватит ли 5 000 000 тенге?",
            "Что было 05.12.2026 в 14:30?",
            "Перевод 12500.50 за 2026-12-05",
            "Сколько ушло за 2025 2026 годы"
    })
    void keepsAmountsAndDates(String text) {
        assertThat(PersonalData.mask(text, new Aliases())).isEqualTo(text);
    }

    @Test
    void givesOneAliasToOneValue() {
        Aliases aliases = new Aliases();

        assertThat(PersonalData.mask("87771234567 и 87770000000, снова 87771234567", aliases))
                .isEqualTo("phone-1 и phone-2, снова phone-1");
    }

    @Test
    void doesNotMixUpPeopleOfDifferentAnswers() {
        Aliases aliases = new Aliases();

        String first = aliases.adopt("Больше всего person-1", Map.of("person-1", "Bob B."));
        String second = aliases.adopt("Больше всего person-1 и person-2",
                Map.of("person-1", "Carol C.", "person-2", "Bob B."));

        assertThat(first).isEqualTo("Больше всего person-1");
        assertThat(second).isEqualTo("Больше всего person-2 и person-1");
    }

    @Test
    void readsAliasesAsTheModelWritesThem() {
        Map<String, String> values = new HashMap<>();
        for (int i = 1; i <= 10; i++) {
            values.put("person-" + i, "Имя$" + i);
        }

        assertThat(Aliases.reveal("Person-1, person\u201110-ға және person-99", values))
                .isEqualTo("Имя$1, Имя$10-ға және person-99");
    }
}
