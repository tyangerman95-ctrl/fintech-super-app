package com.fintech.notification.delivery;

public interface ChannelSender {

    Channel channel();

    boolean deduplicatesByKey();

    void send(OutgoingMessage message);
}
