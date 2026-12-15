package com.fintech.acquiring.common;

import org.springframework.security.oauth2.jwt.Jwt;

public final class Merchants {

    private static final String AUTHORIZED_PARTY = "azp";

    private Merchants() {
    }

    public static String merchantOf(Jwt jwt) {
        return jwt.getClaimAsString(AUTHORIZED_PARTY);
    }
}
