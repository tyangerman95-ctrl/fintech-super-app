package com.fintech.assistant.conversation;

import java.time.Instant;
import java.util.UUID;

public record AnsweredQuestion(UUID id, String text, String answer, Instant askedAt) {
}
