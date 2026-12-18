package com.fintech.assistant.model;

import java.util.function.Function;

public record ModelTool<I>(String name, String description, Class<I> inputType, Function<I, Object> action) {
}
