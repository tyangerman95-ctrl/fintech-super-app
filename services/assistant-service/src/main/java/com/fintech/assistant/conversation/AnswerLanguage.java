package com.fintech.assistant.conversation;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Locale;

public enum AnswerLanguage {
    @JsonProperty("ru") RUSSIAN("ru"),
    @JsonProperty("kk") KAZAKH("kk"),
    @JsonProperty("en") ENGLISH("en");

    private final Locale locale;

    AnswerLanguage(String code) {
        this.locale = Locale.of(code);
    }

    Locale locale() {
        return locale;
    }

    String title() {
        return locale.getDisplayLanguage(Locale.ENGLISH);
    }
}
