package com.fintech.notification.delivery;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class SimulatedChannelsConfiguration {

    @Bean
    ChannelSender pushSender() {
        return new SimulatedChannelSender(Channel.PUSH);
    }

    @Bean
    ChannelSender smsSender() {
        return new SimulatedChannelSender(Channel.SMS);
    }

    @Bean
    ChannelSender emailSender() {
        return new SimulatedChannelSender(Channel.EMAIL);
    }
}
