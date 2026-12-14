package com.fintech.notification.notification;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration(proxyBeanMethods = false)
class NotificationTopicConfiguration {

    private static final int PARTITIONS = 12;

    @Bean
    NewTopic notificationRequestsTopic(@Value("${kafka.replication-factor}") int replicationFactor,
            @Value("${kafka.min-insync-replicas}") int minInsyncReplicas) {
        return TopicBuilder.name(NotificationRequestListener.TOPIC)
                .partitions(PARTITIONS)
                .replicas(replicationFactor)
                .config(TopicConfig.MIN_IN_SYNC_REPLICAS_CONFIG, String.valueOf(minInsyncReplicas))
                .build();
    }
}
