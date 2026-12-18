package com.fintech.assistant.conversation;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record Conversation(List<AnsweredQuestion> questions, @Nullable UUID nextBefore) {
}
