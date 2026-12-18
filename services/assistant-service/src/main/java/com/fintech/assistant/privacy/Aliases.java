package com.fintech.assistant.privacy;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class Aliases {

    private static final Pattern ALIAS = Pattern.compile(Arrays.stream(AliasKind.values())
            .map(AliasKind::prefix)
            .collect(Collectors.joining("|", "\\b(", ")[-\\u2010\\u2011](\\d{1,4})\\b")), Pattern.CASE_INSENSITIVE);

    private final Map<String, String> values = new LinkedHashMap<>();

    public synchronized String of(AliasKind kind, String value) {
        for (Map.Entry<String, String> known : values.entrySet()) {
            if (known.getKey().startsWith(kind.prefix() + "-") && known.getValue().equals(value)) {
                return known.getKey();
            }
        }
        long sameKind = values.keySet().stream().filter(alias -> alias.startsWith(kind.prefix() + "-")).count();
        String alias = kind.prefix() + "-" + (sameKind + 1);
        values.put(alias, value);
        return alias;
    }

    public String adopt(String text, Map<String, String> origin) {
        return replace(text, alias -> {
            String value = origin.get(alias);
            return value == null ? alias : of(kindOf(alias), value);
        });
    }

    public synchronized Map<String, String> values() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    public static String reveal(String text, Map<String, String> values) {
        return replace(text, alias -> values.getOrDefault(alias, alias));
    }

    private static String replace(String text, UnaryOperator<String> replacement) {
        return ALIAS.matcher(text).replaceAll(match -> Matcher.quoteReplacement(
                replacement.apply(match.group(1).toLowerCase(Locale.ROOT) + "-" + match.group(2))));
    }

    private static AliasKind kindOf(String alias) {
        return AliasKind.valueOf(alias.substring(0, alias.indexOf('-')).toUpperCase(Locale.ROOT));
    }
}
