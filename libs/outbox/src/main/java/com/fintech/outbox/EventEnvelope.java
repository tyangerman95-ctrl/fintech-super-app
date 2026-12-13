package com.fintech.outbox;

import java.time.Instant;
import java.util.UUID;

public record EventEnvelope(UUID eventId, String type, int version, Instant occurredAt, Object payload) {
}
