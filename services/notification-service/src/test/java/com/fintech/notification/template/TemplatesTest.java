package com.fintech.notification.template;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class TemplatesTest {

    private final Templates templates = new Templates("ru");

    @Test
    void formatsMoneyForTheLocale() {
        assertThat(MoneyFormat.format(new Money(1_250_000, "KZT"), Locale.forLanguageTag("ru")))
                .isEqualTo("12 500 ₸");
        assertThat(MoneyFormat.format(new Money(1_234_567, "USD"), Locale.forLanguageTag("en")))
                .isEqualTo("12,345.67 $");
        assertThat(MoneyFormat.format(new Money(1_234_567, "KZT"), Locale.forLanguageTag("kk")))
                .isEqualTo("12 345,67 ₸");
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
    void marketplaceTemplatesExistInEveryLanguage() {
        Map<String, String> params = Map.of("productTitle", "Green tea", "quantity", "2");
        Map<String, Money> money = Map.of("amount", new Money(2_400_000, "KZT"));
        for (String locale : Templates.LOCALES) {
            for (String template : List.of("marketplace.order.paid", "marketplace.order.failed",
                    "marketplace.order.refunded", "marketplace.order.received", "marketplace.order.cancelled",
                    "marketplace.payout.sent")) {
                RenderedMessage message = templates.render(template, locale, params, money);
                assertThat(message.locale()).isEqualTo(locale);
                assertThat(message.body()).contains("Green tea", "24").doesNotContain("{", "}");
            }
        }
    }

    @Test
    void everyLanguageUsesTheSamePlaceholders() throws IOException {
        Map<String, Set<String>> expected = placeholders("ru");
        for (String locale : Templates.LOCALES) {
            assertThat(placeholders(locale)).isEqualTo(expected);
        }
    }

    @Test
    void speaksKazakh() {
        RenderedMessage message = templates.render("bank.transfer.received", "kk",
                Map.of("senderName", "Alice S."), Map.of("amount", new Money(1_250_000, "KZT")));

        assertThat(message.locale()).isEqualTo("kk");
        assertThat(message.title()).isEqualTo("Ақша түсті");
        assertThat(message.body()).isEqualTo("Alice S. сізге 12 500 ₸ аударды");
    }

    @Test
    void fallsBackToTheDefaultLanguage() {
        RenderedMessage message = templates.render("bank.transfer.received", "de",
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

    private static Map<String, Set<String>> placeholders(String locale) throws IOException {
        Properties texts = new Properties();
        try (Reader reader = new InputStreamReader(new ClassPathResource(
                "notification-templates/notifications_" + locale + ".properties").getInputStream(),
                StandardCharsets.UTF_8)) {
            texts.load(reader);
        }
        return texts.stringPropertyNames().stream().collect(Collectors.toMap(key -> key,
                key -> Pattern.compile("\\{\\w+}").matcher(texts.getProperty(key)).results()
                        .map(MatchResult::group).collect(Collectors.toSet())));
    }
}
