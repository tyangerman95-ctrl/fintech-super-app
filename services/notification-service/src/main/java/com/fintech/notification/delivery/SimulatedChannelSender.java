package com.fintech.notification.delivery;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class SimulatedChannelSender implements ChannelSender {

    private static final Logger log = LoggerFactory.getLogger(SimulatedChannelSender.class);

    private final Channel channel;

    SimulatedChannelSender(Channel channel) {
        this.channel = channel;
    }

    @Override
    public Channel channel() {
        return channel;
    }

    @Override
    public boolean deduplicatesByKey() {
        return true;
    }

    @Override
    public void send(OutgoingMessage message) {
        log.info("Simulated {} to user {} (key {}): {} | {}", channel, message.userId(), message.idempotencyKey(),
                message.title(), message.body());
    }
}
