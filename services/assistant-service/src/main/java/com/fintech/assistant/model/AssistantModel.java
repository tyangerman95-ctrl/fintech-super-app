package com.fintech.assistant.model;

import java.util.List;

public interface AssistantModel {

    boolean isEnabled();

    String answer(String instructions, List<Turn> history, String question, List<ModelTool<?>> tools);

    record Turn(String question, String answer) {
    }
}
