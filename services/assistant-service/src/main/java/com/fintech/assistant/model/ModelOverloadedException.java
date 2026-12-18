package com.fintech.assistant.model;

public class ModelOverloadedException extends AssistantUnavailableException {

    ModelOverloadedException() {
        super("The model is overloaded");
    }
}
