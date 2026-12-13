package com.fintech.bank.client;

import java.time.Instant;
import java.util.UUID;

public record Client(UUID id, String userId, String phone, String firstName, String lastName, Instant createdAt) {

    public String displayName() {
        return displayName(firstName, lastName);
    }

    public static String displayName(String firstName, String lastName) {
        return firstName + " " + lastName.charAt(0) + ".";
    }
}
