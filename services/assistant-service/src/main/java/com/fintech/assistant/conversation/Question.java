package com.fintech.assistant.conversation;

import com.fintech.assistant.privacy.Aliases;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record Question(UUID id, @Nullable String original, String text, String answer, Map<String, String> aliases,
        Instant askedAt) {

    AnsweredQuestion revealed() {
        return new AnsweredQuestion(id, original == null ? Aliases.reveal(text, aliases) : original,
                Aliases.reveal(answer, aliases), askedAt);
    }
}
