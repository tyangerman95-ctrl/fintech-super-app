package com.fintech.bank.client;

import java.time.Instant;
import java.util.UUID;

public record ClientResponse(UUID id, String phone, String firstName, String lastName, Instant createdAt) {

    static ClientResponse from(Client client) {
        return new ClientResponse(client.id(), client.phone(), client.firstName(), client.lastName(),
                client.createdAt());
    }
}
