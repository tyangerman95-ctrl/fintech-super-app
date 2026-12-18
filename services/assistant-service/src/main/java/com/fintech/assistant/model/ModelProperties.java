package com.fintech.assistant.model;

import java.time.Duration;
import org.springframework.ai.google.genai.common.GoogleGenAiThinkingLevel;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("assistant.model")
record ModelProperties(String apiKey, String name, String url, GoogleGenAiThinkingLevel thinkingLevel,
        int maxOutputTokens, int maxToolCalls, Duration callTimeout, Duration answerTimeout) {

    @Override
    public String toString() {
        return "ModelProperties[name=" + name + ", url=" + url + "]";
    }
}
