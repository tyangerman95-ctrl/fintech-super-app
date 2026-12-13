package com.fintech.outbox;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.kafka.config.TopicBuilder;

public class EventTopics {

    public static final int PARTITIONS = 12;

    private final int replicationFactor;
    private final int minInsyncReplicas;

    public EventTopics(int replicationFactor, int minInsyncReplicas) {
        this.replicationFactor = replicationFactor;
        this.minInsyncReplicas = minInsyncReplicas;
    }

    public NewTopic declare(String name) {
        return TopicBuilder.name(name)
                .partitions(PARTITIONS)
                .replicas(replicationFactor)
                .config(TopicConfig.MIN_IN_SYNC_REPLICAS_CONFIG, String.valueOf(minInsyncReplicas))
                .build();
    }
}
