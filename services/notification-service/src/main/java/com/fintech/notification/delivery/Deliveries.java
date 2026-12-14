package com.fintech.notification.delivery;

import com.fintech.notification.common.Ids;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class Deliveries {

    private final DeliveryRepository deliveries;

    Deliveries(DeliveryRepository deliveries) {
        this.deliveries = deliveries;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void schedule(UUID notificationId, Set<Channel> channels, Instant now) {
        channels.stream().sorted().forEach(channel -> deliveries.insert(Ids.newId(), notificationId, channel, now));
    }
}
