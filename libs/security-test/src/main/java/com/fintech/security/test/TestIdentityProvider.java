package com.fintech.security.test;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.springframework.test.context.DynamicPropertyRegistry;

public final class TestIdentityProvider {

    public static final String ISSUER = "http://test-identity-provider/realms/fintech";
    private static final String JWKS_PATH = "/realms/fintech/protocol/openid-connect/certs";

    private static final RSAKey SIGNING_KEY = generateKey();
    private static final RSAKey FOREIGN_KEY = generateKey();
    private static final HttpServer SERVER = startServer();

    private TestIdentityProvider() {
    }

    public static void register(DynamicPropertyRegistry registry) {
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> ISSUER);
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", TestIdentityProvider::jwkSetUri);
    }

    public static String jwkSetUri() {
        return "http://localhost:" + SERVER.getAddress().getPort() + JWKS_PATH;
    }

    public static String userToken(String userId, String... audiences) {
        return sign(SIGNING_KEY, claims(userId, "fintech-app", ISSUER, Duration.ofHours(1), audiences));
    }

    public static String userToken(String userId, Duration lifetime, String... audiences) {
        return sign(SIGNING_KEY, claims(userId, "fintech-web", ISSUER, lifetime, audiences));
    }

    public static String idToken(String userId, String clientId, String nonce) {
        return sign(SIGNING_KEY, new JWTClaimsSet.Builder(
                claims(userId, clientId, ISSUER, Duration.ofMinutes(5), clientId)).claim("nonce", nonce).build());
    }

    public static String serviceToken(String clientId, String... audiences) {
        return sign(SIGNING_KEY,
                claims("service-account-" + clientId, clientId, ISSUER, Duration.ofHours(1), audiences));
    }

    public static String expiredToken(String clientId, String... audiences) {
        return sign(SIGNING_KEY, claims(clientId, clientId, ISSUER, Duration.ofMinutes(-5), audiences));
    }

    public static String tokenFromOtherIssuer(String clientId, String... audiences) {
        return sign(SIGNING_KEY,
                claims(clientId, clientId, "http://other-issuer/realms/fintech", Duration.ofHours(1), audiences));
    }

    public static String tokenWithForeignKey(String clientId, String... audiences) {
        return sign(FOREIGN_KEY, claims(clientId, clientId, ISSUER, Duration.ofHours(1), audiences));
    }

    private static JWTClaimsSet claims(String subject, String clientId, String issuer, Duration lifetime,
            String... audiences) {
        Instant now = Instant.now();
        return new JWTClaimsSet.Builder()
                .jwtID(UUID.randomUUID().toString())
                .issuer(issuer)
                .subject(subject)
                .audience(List.of(audiences))
                .claim("azp", clientId)
                .claim("preferred_username", subject)
                .issueTime(Date.from(now.minusSeconds(60)))
                .expirationTime(Date.from(now.plus(lifetime)))
                .build();
    }

    private static String sign(RSAKey key, JWTClaimsSet claims) {
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(),
                    claims);
            jwt.sign(new RSASSASigner(key));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    private static RSAKey generateKey() {
        try {
            return new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString()).generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpServer startServer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            byte[] jwks = new JWKSet(SIGNING_KEY.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            server.createContext(JWKS_PATH, exchange -> {
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, jwks.length);
                try (OutputStream body = exchange.getResponseBody()) {
                    body.write(jwks);
                }
            });
            server.setExecutor(null);
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
