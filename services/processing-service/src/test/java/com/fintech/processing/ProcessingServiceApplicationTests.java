package com.fintech.processing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.TopicDescription;
import org.junit.jupiter.api.Test;

class ProcessingServiceApplicationTests extends ProcessingIntegrationTest {

    @Test
    void healthIsUp() {
        ApiResponse response = getJson("/actuator/health");

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.body().get("status").asString()).isEqualTo("UP");
    }

    @Test
    void declaresPaymentsTopicWithTwelvePartitions() throws Exception {
        Properties properties = new Properties();
        properties.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        try (Admin admin = Admin.create(properties)) {
            Map<String, TopicDescription> topics = admin.describeTopics(List.of(TOPIC)).allTopicNames().get();

            assertThat(topics.get(TOPIC).partitions()).hasSize(12);
        }
    }
}
