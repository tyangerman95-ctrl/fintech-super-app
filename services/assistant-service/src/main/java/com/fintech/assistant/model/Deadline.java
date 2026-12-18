package com.fintech.assistant.model;

import java.time.Duration;

final class Deadline {

    private final long endsAt;

    private Deadline(long endsAt) {
        this.endsAt = endsAt;
    }

    static Deadline in(Duration duration) {
        return new Deadline(System.nanoTime() + duration.toNanos());
    }

    void requireTimeFor(Duration step) {
        if (endsAt - System.nanoTime() < step.toNanos()) {
            throw new AssistantUnavailableException("No time left to answer");
        }
    }
}
