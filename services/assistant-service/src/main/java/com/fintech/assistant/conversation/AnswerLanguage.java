package com.fintech.assistant.conversation;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum AnswerLanguage {
    @JsonProperty("ru") RUSSIAN("Russian"),
    @JsonProperty("kk") KAZAKH("Kazakh"),
    @JsonProperty("en") ENGLISH("English");

    private final String title;

    AnswerLanguage(String title) {
        this.title = title;
    }

    String title() {
        return title;
    }
}
