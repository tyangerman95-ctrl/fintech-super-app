package com.fintech.assistant.conversation;

import com.fintech.assistant.privacy.Aliases;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

record Question(UUID id, String text, String answer, Map<String, String> aliases, Instant askedAt) {

    AnsweredQuestion revealed() {
        return new AnsweredQuestion(id, Aliases.reveal(text, aliases), Aliases.reveal(answer, aliases), askedAt);
    }
}
