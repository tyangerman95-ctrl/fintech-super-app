package com.fintech.notification.template;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TemplatesTest {

    private final Templates templates = new Templates("ru");

    @Test
    void formatsMoneyForTheLocale() {
        assertThat(MoneyFormat.format(new Money(1_250_000, "KZT"), Locale.forLanguageTag("ru")))
                .isEqualTo("12 500 ₸");
        assertThat(MoneyFormat.format(new Money(1_234_567, "USD"), Locale.forLanguageTag("en")))
                .isEqualTo("12,345.67 $");
        assertThat(MoneyFormat.format(new Money(100, "JPY"), Locale.forLanguageTag("en")))
                .isEqualTo("100 JPY");
    }

    @Test
    void everyTemplateExistsInEveryLanguage() {
        for (String locale : Templates.LOCALES) {
            assertThat(templates.render("bank.transfer.sent", locale, Map.of("recipientName", "Bob B."),
                    Map.of("amount", new Money(100, "KZT"))).locale()).isEqualTo(locale);
            assertThat(templates.render("bank.transfer.received", locale, Map.of("senderName", "Alice S."),
                    Map.of("amount", new Money(100, "KZT"))).locale()).isEqualTo(locale);
            assertThat(templates.render("bank.transfer.failed", locale, Map.of("recipientName", "Bob B."),
                    Map.of("amount", new Money(100, "KZT"))).locale()).isEqualTo(locale);
        }
    }

    @Test
    void fallsBackToTheDefaultLanguage() {
        RenderedMessage message = templates.render("bank.transfer.received", "kk",
                Map.of("senderName", "Alice S."), Map.of("amount", new Money(100, "KZT")));

        assertThat(message.locale()).isEqualTo("ru");
        assertThat(message.body()).isEqualTo("Alice S. перевёл(а) вам 1 ₸");
    }

    @Test
    void rejectsUnknownTemplatesAndMissingParameters() {
        assertThatThrownBy(() -> templates.render("bank.unknown", "ru", Map.of(), Map.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bank.unknown");
        assertThatThrownBy(() -> templates.render("bank.transfer.sent", "ru", Map.of(), Map.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("amount");
    }
}
