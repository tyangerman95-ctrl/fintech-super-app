package com.fintech.notification.template;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class Templates {

    public static final List<String> LOCALES = List.of("ru", "kk", "en");

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([a-zA-Z][a-zA-Z0-9]*)}");

    private final Map<String, Properties> bundles;
    private final String defaultLocale;

    Templates(@Value("${notification.default-locale}") String defaultLocale) {
        this.defaultLocale = defaultLocale;
        this.bundles = LOCALES.stream().collect(Collectors.toMap(Function.identity(), Templates::load));
    }

    public String defaultLocale() {
        return defaultLocale;
    }

    public RenderedMessage render(String template, String locale, Map<String, String> params,
            Map<String, Money> money) {
        Properties own = bundles.get(locale);
        String resolvedLocale = own != null && own.containsKey(template + ".title") ? locale : defaultLocale;
        Properties bundle = bundles.get(resolvedLocale);
        if (!bundle.containsKey(template + ".title") || !bundle.containsKey(template + ".body")) {
            throw new UnknownTemplateException(template);
        }
        Locale textLocale = Locale.forLanguageTag(resolvedLocale);
        return new RenderedMessage(resolvedLocale,
                fill(template, bundle.getProperty(template + ".title"), params, money, textLocale),
                fill(template, bundle.getProperty(template + ".body"), params, money, textLocale));
    }

    private static String fill(String template, String text, Map<String, String> params, Map<String, Money> money,
            Locale locale) {
        Matcher matcher = PLACEHOLDER.matcher(text);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String name = matcher.group(1);
            String value;
            if (money.containsKey(name)) {
                value = MoneyFormat.format(money.get(name), locale);
            } else if (params.containsKey(name)) {
                value = params.get(name);
            } else {
                throw new MissingTemplateParameterException(template, name);
            }
            matcher.appendReplacement(result, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static Properties load(String locale) {
        ClassPathResource resource = new ClassPathResource("notification-templates/notifications_" + locale
                + ".properties");
        Properties properties = new Properties();
        try (Reader reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return properties;
    }
}
