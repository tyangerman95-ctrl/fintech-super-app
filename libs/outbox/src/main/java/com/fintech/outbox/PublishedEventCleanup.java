package com.fintech.outbox;

import java.time.Duration;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;

public class PublishedEventCleanup {

    private final JdbcClient jdbc;
    private final Duration retention;

    public PublishedEventCleanup(JdbcClient jdbc, Duration retention) {
        this.jdbc = jdbc;
        this.retention = retention;
    }

    @Scheduled(fixedDelayString = "${outbox.cleanup-interval:PT1H}")
    @SchedulerLock(name = "outbox-cleanup", lockAtMostFor = "PT10M")
    public void deletePublishedEvents() {
        jdbc.sql("""
                        DELETE FROM outbox
                        WHERE published_at < now() - make_interval(secs => :retentionSeconds)
                        """)
                .param("retentionSeconds", retention.toSeconds())
                .update();
    }
}
