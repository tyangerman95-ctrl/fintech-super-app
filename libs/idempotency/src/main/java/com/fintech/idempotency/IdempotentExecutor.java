package com.fintech.idempotency;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

public class IdempotentExecutor {

    public static final String HEADER = "Idempotency-Key";
    private static final int MAX_KEY_LENGTH = 100;

    private final JdbcClient jdbc;
    private final JsonMapper jsonMapper;
    private final TransactionTemplate businessTransaction;
    private final TransactionTemplate separateTransaction;
    private final Duration lease;

    public IdempotentExecutor(JdbcClient jdbc, JsonMapper jsonMapper, PlatformTransactionManager transactionManager,
            Duration lease) {
        this.jdbc = jdbc;
        this.jsonMapper = jsonMapper;
        this.lease = lease;
        this.businessTransaction = new TransactionTemplate(transactionManager);
        this.separateTransaction = new TransactionTemplate(transactionManager);
        this.separateTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public <T> T execute(String key, Object request, Class<T> responseType, Supplier<T> action) {
        validate(key);
        String requestHash = hash(request);

        if (!claim(key, requestHash)) {
            return replay(key, requestHash, responseType);
        }

        try {
            return businessTransaction.execute(status -> {
                T response = action.get();
                complete(key, response);
                return response;
            });
        } catch (RuntimeException e) {
            release(key);
            throw e;
        }
    }

    public <T> T executeOutsideTransaction(String key, Object request, Class<T> responseType, Supplier<T> action) {
        validate(key);
        String requestHash = hash(request);

        if (!claim(key, requestHash)) {
            return replay(key, requestHash, responseType);
        }

        T response;
        try {
            response = action.get();
        } catch (RuntimeException e) {
            release(key);
            throw e;
        }
        separateTransaction.executeWithoutResult(status -> complete(key, response));
        return response;
    }

    private void validate(String key) {
        if (key == null || key.isBlank() || key.length() > MAX_KEY_LENGTH) {
            throw new InvalidIdempotencyKeyException(MAX_KEY_LENGTH);
        }
    }

    private boolean claim(String key, String requestHash) {
        Integer inserted = separateTransaction.execute(status -> jdbc.sql("""
                        INSERT INTO idempotency_keys (idempotency_key, request_hash, status, claimed_at)
                        VALUES (:key, :hash, 'IN_PROGRESS', now())
                        ON CONFLICT (idempotency_key) DO UPDATE SET claimed_at = now()
                        WHERE idempotency_keys.status = 'IN_PROGRESS'
                          AND idempotency_keys.request_hash = EXCLUDED.request_hash
                          AND idempotency_keys.claimed_at < now() - make_interval(secs => :leaseSeconds)
                        """)
                .param("key", key)
                .param("hash", requestHash)
                .param("leaseSeconds", lease.toSeconds())
                .update());
        return inserted != null && inserted == 1;
    }

    private <T> T replay(String key, String requestHash, Class<T> responseType) {
        StoredKey stored = find(key).orElseThrow(() -> new IdempotentRequestInProgressException(key));

        if (!stored.requestHash().equals(requestHash)) {
            throw new IdempotencyKeyReusedException(key);
        }
        if (!"COMPLETED".equals(stored.status())) {
            throw new IdempotentRequestInProgressException(key);
        }
        return jsonMapper.readValue(stored.responseBody(), responseType);
    }

    private Optional<StoredKey> find(String key) {
        return jdbc.sql("""
                        SELECT request_hash, status, response_body
                        FROM idempotency_keys
                        WHERE idempotency_key = :key
                        """)
                .param("key", key)
                .query(StoredKey.class)
                .optional();
    }

    private void complete(String key, Object response) {
        jdbc.sql("""
                        UPDATE idempotency_keys
                        SET status = 'COMPLETED', response_body = :body, completed_at = now()
                        WHERE idempotency_key = :key
                        """)
                .param("key", key)
                .param("body", jsonMapper.writeValueAsString(response))
                .update();
    }

    private void release(String key) {
        separateTransaction.executeWithoutResult(status -> jdbc.sql("""
                        DELETE FROM idempotency_keys
                        WHERE idempotency_key = :key AND status = 'IN_PROGRESS'
                        """)
                .param("key", key)
                .update());
    }

    private String hash(Object request) {
        String canonical = request.getClass().getName() + ":" + jsonMapper.writeValueAsString(request);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private record StoredKey(String requestHash, String status, String responseBody) {
    }
}
