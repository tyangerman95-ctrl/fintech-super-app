package com.fintech.assistant.privacy;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PersonalData {

    private static final Map<AliasKind, Pattern> PATTERNS = new LinkedHashMap<>();

    static {
        PATTERNS.put(AliasKind.EMAIL, Pattern.compile("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+"));
        PATTERNS.put(AliasKind.IBAN,
                Pattern.compile("\\bKZ\\d{2}(?:[ ]?[A-Z0-9]{4}){4}\\b", Pattern.CASE_INSENSITIVE));
        PATTERNS.put(AliasKind.CARD, Pattern.compile("(?<!\\d)\\d{4}(?:[ -]?\\d{4}){3}(?!\\d)"));
        PATTERNS.put(AliasKind.PHONE, Pattern.compile(
                "(?<!\\d)(?:(?:\\+?7|8)[\\s(-]*)?7\\d{2}[\\s)-]*\\d{3}[\\s-]*\\d{2}[\\s-]*\\d{2}(?!\\d)"));
        PATTERNS.put(AliasKind.IIN, Pattern.compile("(?<!\\d)\\d{12}(?!\\d)"));
    }

    private PersonalData() {
    }

    public static String mask(String text, Aliases aliases) {
        String masked = text;
        for (Map.Entry<String, String> known : aliases.values().entrySet()) {
            masked = masked.replace(known.getValue(), known.getKey());
        }
        for (Map.Entry<AliasKind, Pattern> pattern : PATTERNS.entrySet()) {
            masked = pattern.getValue().matcher(masked).replaceAll(match ->
                    Matcher.quoteReplacement(aliases.of(pattern.getKey(), match.group())));
        }
        return masked;
    }
}
