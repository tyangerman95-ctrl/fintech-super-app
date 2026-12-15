package com.fintech.outbox;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.json.JsonMapper;

@AutoConfiguration
public class OutboxAutoConfiguration {

    @Bean
    OutboxWriter outboxWriter(JdbcClient jdbc, JsonMapper jsonMapper) {
        return new OutboxWriter(jdbc, jsonMapper);
    }

    @Bean
    OutboxPublisher outboxPublisher(JdbcClient jdbc, KafkaTemplate<String, String> kafka,
            @Value("${outbox.batch-size:200}") int batchSize,
            @Value("${outbox.send-timeout:PT15S}") Duration sendTimeout) {
        return new OutboxPublisher(jdbc, kafka, batchSize, sendTimeout);
    }

    @Bean
    OutboxMetrics outboxMetrics(JdbcClient jdbc) {
        return new OutboxMetrics(jdbc);
    }

    @Bean
    PublishedEventCleanup publishedEventCleanup(JdbcClient jdbc,
            @Value("${outbox.retention:PT72H}") Duration retention) {
        return new PublishedEventCleanup(jdbc, retention);
    }

    @Bean
    EventTopics eventTopics(@Value("${kafka.replication-factor:1}") int replicationFactor,
            @Value("${kafka.min-insync-replicas:1}") int minInsyncReplicas) {
        return new EventTopics(replicationFactor, minInsyncReplicas);
    }
}
