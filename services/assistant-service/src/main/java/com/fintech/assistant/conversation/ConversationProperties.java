package com.fintech.assistant.conversation;

import java.time.Duration;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("assistant")
record ConversationProperties(int dailyLimit, int remembered, Duration answerLease, Duration retention,
        ZoneId timeZone) {
}
