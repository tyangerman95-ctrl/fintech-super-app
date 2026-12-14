package com.fintech.notification.delivery;

import com.fintech.notification.common.Timestamps;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class DeliveryWorker {

    private static final Logger log = LoggerFactory.getLogger(DeliveryWorker.class);
    private static final String INTERRUPTED = "The previous attempt was interrupted and the provider cannot "
            + "deduplicate; the message may have been sent";

    private final DeliveryRepository deliveries;
    private final Map<Channel, ChannelSender> senders;
    private final DeliveryProperties properties;

    DeliveryWorker(DeliveryRepository deliveries, List<ChannelSender> senders, DeliveryProperties properties) {
        this.deliveries = deliveries;
        this.senders = senders.stream().collect(Collectors.toMap(ChannelSender::channel, Function.identity()));
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${notification.delivery.interval}")
    void deliverDue() {
        for (ClaimedDelivery claimed : deliveries.claimDue(Timestamps.now(), properties.batchSize(),
                properties.lease())) {
            deliver(claimed);
        }
    }

    private void deliver(ClaimedDelivery claimed) {
        OutgoingMessage message = claimed.message();
        ChannelSender sender = senders.get(message.channel());
        if (claimed.interrupted() && !sender.deduplicatesByKey()) {
            log.error("Delivery {} by {} is uncertain: {}", message.deliveryId(), message.channel(), INTERRUPTED);
            deliveries.markUncertain(message.deliveryId(), INTERRUPTED);
            return;
        }
        try {
            sender.send(message);
            deliveries.markSent(message.deliveryId(), Timestamps.now());
        } catch (DeliveryRejectedException e) {
            log.error("Delivery {} by {} rejected: {}", message.deliveryId(), message.channel(), e.getMessage());
            deliveries.markFailed(message.deliveryId(), e.getMessage());
        } catch (DeliveryOutcomeUnknownException e) {
            if (sender.deduplicatesByKey()) {
                retryOrGiveUp(message, e);
            } else {
                log.error("Delivery {} by {} is uncertain: {}", message.deliveryId(), message.channel(),
                        e.getMessage());
                deliveries.markUncertain(message.deliveryId(), e.getMessage());
            }
        } catch (RuntimeException e) {
            retryOrGiveUp(message, e);
        }
    }

    private void retryOrGiveUp(OutgoingMessage message, RuntimeException e) {
        String error = String.valueOf(e.getMessage());
        if (message.attempt() >= properties.maxAttempts()) {
            log.error("Delivery {} by {} failed after {} attempts: {}", message.deliveryId(), message.channel(),
                    message.attempt(), error);
            deliveries.markFailed(message.deliveryId(), error);
        } else {
            log.warn("Delivery {} by {} failed, attempt {}: {}", message.deliveryId(), message.channel(),
                    message.attempt(), error);
            deliveries.markForRetry(message.deliveryId(), error,
                    Timestamps.now().plus(properties.backoffAfter(message.attempt())));
        }
    }
}
