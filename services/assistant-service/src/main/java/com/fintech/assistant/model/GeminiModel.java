package com.fintech.assistant.model;

import com.google.genai.errors.ApiException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;

class GeminiModel implements AssistantModel {

    static final String DEPENDENCY = "gemini";
    private static final Logger log = LoggerFactory.getLogger(GeminiModel.class);

    private final ChatModel chat;
    private final ToolCallingManager toolCalls;
    private final ModelProperties properties;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;
    private final MeterRegistry meters;

    GeminiModel(ChatModel chat, ToolCallingManager toolCalls, ModelProperties properties,
            CircuitBreaker circuitBreaker, Retry retry, MeterRegistry meters) {
        this.chat = chat;
        this.toolCalls = toolCalls;
        this.properties = properties;
        this.circuitBreaker = circuitBreaker;
        this.retry = retry;
        this.meters = meters;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    @Override
    public String answer(String instructions, List<Turn> history, String question, List<ModelTool<?>> tools) {
        Deadline deadline = Deadline.in(properties.answerTimeout());
        GoogleGenAiChatOptions options = options(tools);
        Prompt prompt = new Prompt(messages(instructions, history, question), options);
        ChatResponse response = call(prompt, deadline);
        while (response.hasToolCalls()) {
            deadline.requireTimeFor(properties.callTimeout());
            prompt = new Prompt(toolCalls.executeToolCalls(prompt, response).conversationHistory(), options);
            response = call(prompt, deadline);
        }
        return textOf(response);
    }

    private ChatResponse call(Prompt prompt, Deadline deadline) {
        try {
            ChatResponse response = Retry.decorateSupplier(retry, () -> {
                deadline.requireTimeFor(properties.callTimeout());
                return circuitBreaker.executeSupplier(() -> send(prompt));
            }).get();
            countTokens(response);
            return response;
        } catch (CallNotPermittedException e) {
            throw new AssistantUnavailableException("Circuit breaker for the model is open");
        }
    }

    private ChatResponse send(Prompt prompt) {
        try {
            return chat.call(prompt);
        } catch (RuntimeException e) {
            throw translate(e);
        }
    }

    private static RuntimeException translate(RuntimeException failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof ApiException refusal) {
                if (refusal.code() == 429) {
                    log.warn("Gemini quota is used up: {}", refusal.message());
                    return new ModelQuotaExceededException();
                }
                log.warn("Gemini answered with status {} {}", refusal.code(), refusal.status());
                return refusal.code() >= 500 ? new ModelOverloadedException()
                        : new AssistantUnavailableException("The model refused the request");
            }
        }
        log.warn("Gemini did not answer: {}", failure.getCause() == null ? failure.getClass().getSimpleName()
                : failure.getCause().getClass().getSimpleName());
        return new AssistantUnavailableException("The model did not answer");
    }

    private static String textOf(ChatResponse response) {
        String text = response.getResult() == null ? null : response.getResult().getOutput().getText();
        if (text == null || text.isBlank()) {
            throw new AnswerBlockedException();
        }
        return text.strip();
    }

    private void countTokens(ChatResponse response) {
        meters.counter("assistant.tokens", "direction", "input")
                .increment(response.getMetadata().getUsage().getPromptTokens());
        meters.counter("assistant.tokens", "direction", "output")
                .increment(response.getMetadata().getUsage().getCompletionTokens());
    }

    private GoogleGenAiChatOptions options(List<ModelTool<?>> tools) {
        return GoogleGenAiChatOptions.builder()
                .model(properties.name())
                .maxOutputTokens(properties.maxOutputTokens())
                .thinkingLevel(properties.thinkingLevel())
                .toolCallbacks(tools.stream().<ToolCallback>map(GeminiModel::callback).toList())
                .build();
    }

    private static <I> ToolCallback callback(ModelTool<I> tool) {
        return FunctionToolCallback.builder(tool.name(), tool.action())
                .description(tool.description())
                .inputType(tool.inputType())
                .build();
    }

    private static List<Message> messages(String instructions, List<Turn> history, String question) {
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(instructions));
        for (Turn turn : history) {
            messages.add(new UserMessage(turn.question()));
            messages.add(new AssistantMessage(turn.answer()));
        }
        messages.add(new UserMessage(question));
        return messages;
    }
}
