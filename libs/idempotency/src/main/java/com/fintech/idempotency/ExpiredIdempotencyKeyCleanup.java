package com.fintech.idempotency;

import java.time.Duration;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;

public class ExpiredIdempotencyKeyCleanup {

    private final JdbcClient jdbc;
    private final Duration ttl;

    public ExpiredIdempotencyKeyCleanup(JdbcClient jdbc, Duration ttl) {
        this.jdbc = jdbc;
        this.ttl = ttl;
    }

    @Scheduled(fixedDelayString = "${idempotency.cleanup-interval:PT1H}")
    @SchedulerLock(name = "idempotency-key-cleanup", lockAtMostFor = "PT10M")
    public void deleteExpiredKeys() {
        jdbc.sql("""
                        DELETE FROM idempotency_keys
                        WHERE created_at < now() - make_interval(secs => :ttlSeconds)
                        """)
                .param("ttlSeconds", ttl.toSeconds())
                .update();
    }
}
