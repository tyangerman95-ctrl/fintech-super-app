package com.fintech.assistant.access;

import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

public final class UserAccess {

    private final UnaryOperator<String> exchange;
    private final Map<String, String> tokens = new HashMap<>();

    UserAccess(UnaryOperator<String> exchange) {
        this.exchange = exchange;
    }

    public synchronized String authorizationFor(String service) {
        return "Bearer " + tokens.computeIfAbsent(service, exchange);
    }
}
