package com.fintech.assistant.conversation;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

@Component
class Instructions {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE, yyyy-MM-dd", Locale.ENGLISH);

    private final String template;
    private final ConversationProperties properties;

    Instructions(@Value("classpath:prompts/instructions.txt") Resource template, ConversationProperties properties) {
        try {
            this.template = template.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        this.properties = properties;
    }

    String in(AnswerLanguage language) {
        return template
                .replace("{today}", DAY.format(LocalDate.now(properties.timeZone())))
                .replace("{zone}", properties.timeZone().getId())
                .replace("{language}", language.title());
    }
}
