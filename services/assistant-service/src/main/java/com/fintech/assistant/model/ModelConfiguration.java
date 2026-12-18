package com.fintech.assistant.model;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.model.tool.DefaultToolCallingManager;
import org.springframework.ai.model.tool.ToolCallLimitBehavior;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.tool.execution.ToolExecutionException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;

@Configuration(proxyBeanMethods = false)
class ModelConfiguration {

    private static final String API_VERSION = "v1beta";

    @Bean
    AssistantModel assistantModel(ModelProperties properties, CircuitBreakerRegistry circuitBreakers,
            RetryRegistry retries, ObservationRegistry observations, MeterRegistry meters) {
        if (properties.apiKey().isBlank()) {
            return new DisabledModel();
        }
        ToolCallingManager tools = DefaultToolCallingManager.builder()
                .observationRegistry(observations)
                .maxTotalToolCalls(properties.maxToolCalls())
                .onLimitExceeded(ToolCallLimitBehavior.THROW)
                .toolExecutionExceptionProcessor(ModelConfiguration::rethrow)
                .build();
        GoogleGenAiChatModel chat = new GoogleGenAiChatModel(client(properties),
                GoogleGenAiChatOptions.builder().model(properties.name()).build(), tools,
                new RetryTemplate(RetryPolicy.withMaxRetries(0)), observations);
        return new GeminiModel(chat, tools, properties, circuitBreakers.circuitBreaker(GeminiModel.DEPENDENCY),
                retries.retry(GeminiModel.DEPENDENCY), meters);
    }

    private static Client client(ModelProperties properties) {
        return Client.builder()
                .apiKey(properties.apiKey())
                .vertexAI(false)
                .httpOptions(HttpOptions.builder()
                        .baseUrl(properties.url())
                        .apiVersion(API_VERSION)
                        .timeout(Math.toIntExact(properties.callTimeout().toMillis()))
                        .retryOptions(HttpRetryOptions.builder().attempts(1).build())
                        .build())
                .build();
    }

    private static String rethrow(ToolExecutionException e) {
        throw e.getCause() instanceof RuntimeException cause ? cause : e;
    }
}
