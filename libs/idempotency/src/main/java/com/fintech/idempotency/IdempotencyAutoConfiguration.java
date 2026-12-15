package com.fintech.idempotency;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.json.JsonMapper;

@AutoConfiguration
public class IdempotencyAutoConfiguration {

    @Bean
    IdempotentExecutor idempotentExecutor(JdbcClient jdbc, JsonMapper jsonMapper,
            PlatformTransactionManager transactionManager, @Value("${idempotency.lease:PT2M}") Duration lease) {
        return new IdempotentExecutor(jdbc, jsonMapper, transactionManager, lease);
    }

    @Bean
    ExpiredIdempotencyKeyCleanup expiredIdempotencyKeyCleanup(JdbcClient jdbc,
            @Value("${idempotency.ttl:PT24H}") Duration ttl) {
        return new ExpiredIdempotencyKeyCleanup(jdbc, ttl);
    }

    @Bean
    IdempotencyExceptionHandler idempotencyExceptionHandler() {
        return new IdempotencyExceptionHandler();
    }
}
