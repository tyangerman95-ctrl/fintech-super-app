package com.fintech.accounts.ledger;

import com.fintech.outbox.EventTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class AccountTopicConfiguration {

    @Bean
    NewTopic accountsTopic(EventTopics topics) {
        return topics.declare(AccountEvents.TOPIC);
    }
}
