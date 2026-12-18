package com.fintech.assistant.model;

import java.util.List;

class DisabledModel implements AssistantModel {

    @Override
    public boolean isEnabled() {
        return false;
    }

    @Override
    public String answer(String instructions, List<Turn> history, String question, List<ModelTool<?>> tools) {
        throw new AssistantUnavailableException("The model is turned off");
    }
}
