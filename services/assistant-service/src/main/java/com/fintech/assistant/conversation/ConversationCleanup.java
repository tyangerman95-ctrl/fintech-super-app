package com.fintech.assistant.conversation;

import com.fintech.assistant.common.Timestamps;
import java.time.LocalDate;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ConversationCleanup {

    private final QuestionRepository questions;
    private final DailyUsageRepository usage;
    private final ConversationProperties properties;

    ConversationCleanup(QuestionRepository questions, DailyUsageRepository usage,
            ConversationProperties properties) {
        this.questions = questions;
        this.usage = usage;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${assistant.cleanup-interval}")
    @SchedulerLock(name = "conversation-cleanup", lockAtMostFor = "PT10M")
    public void deleteOldQuestions() {
        questions.deleteAskedBefore(Timestamps.now().minus(properties.retention()));
        usage.deleteBefore(LocalDate.now(properties.timeZone()).minusDays(1));
    }
}
