package com.fintech.assistant.privacy;

import java.util.Locale;

public enum AliasKind {
    PERSON,
    ACCOUNT,
    PHONE,
    CARD,
    IIN,
    IBAN,
    EMAIL;

    String prefix() {
        return name().toLowerCase(Locale.ROOT);
    }
}
