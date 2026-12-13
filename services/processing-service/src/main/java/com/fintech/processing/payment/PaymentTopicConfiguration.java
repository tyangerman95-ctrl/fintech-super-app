package com.fintech.processing.payment;

import com.fintech.outbox.EventTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class PaymentTopicConfiguration {

    @Bean
    NewTopic paymentsTopic(EventTopics topics) {
        return topics.declare(PaymentEvents.TOPIC);
    }
}
