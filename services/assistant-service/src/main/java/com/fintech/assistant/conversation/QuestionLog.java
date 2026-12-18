package com.fintech.assistant.conversation;

import com.fintech.assistant.common.Ids;
import com.fintech.assistant.common.Timestamps;
import com.fintech.assistant.conversation.QuestionRepository.Claim;
import com.fintech.assistant.privacy.Aliases;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class QuestionLog {

    private final QuestionRepository questions;
    private final DailyUsageRepository usage;
    private final ConversationProperties properties;

    QuestionLog(QuestionRepository questions, DailyUsageRepository usage, ConversationProperties properties) {
        this.questions = questions;
        this.usage = usage;
        this.properties = properties;
    }

    Optional<Question> answered(String userId, String idempotencyKey) {
        return questions.findAnswered(userId, idempotencyKey);
    }

    List<Question> page(String userId, UUID before, int limit) {
        return questions.findAnswered(userId, before, limit);
    }

    int questionsLeft(String userId) {
        return Math.max(0, properties.dailyLimit() - usage.used(userId, today()));
    }

    @Transactional
    Started start(String userId, String idempotencyKey, String original, String text, Aliases aliases) {
        Instant now = Timestamps.now();
        Claim claim = questions.claim(Ids.newId(), userId, idempotencyKey, original, text,
                aliases.values(), now, now.minus(properties.answerLease())).orElseThrow(QuestionInProgressException::new);
        LocalDate day = today();
        if (!usage.take(userId, day, properties.dailyLimit())) {
            throw new DailyLimitReachedException();
        }
        return new Started(claim, userId, day, original);
    }

    Question finish(Started started, String text, String answer, Aliases aliases) {
        questions.saveAnswer(started.claim(), text, answer, aliases.values(), Timestamps.now());
        return new Question(started.claim().id(), started.original(), text, answer, aliases.values(),
                started.claim().askedAt());
    }

    @Transactional
    void fail(Started started) {
        if (questions.markFailed(started.claim())) {
            usage.giveBack(started.userId(), started.day());
        }
    }

    void forget(String userId) {
        questions.deleteAll(userId);
    }

    private LocalDate today() {
        return LocalDate.now(properties.timeZone());
    }

    record Started(Claim claim, String userId, LocalDate day, String original) {
    }
}
