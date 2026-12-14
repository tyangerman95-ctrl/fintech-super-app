package com.fintech.notification.delivery;

public class DeliveryRejectedException extends RuntimeException {

    public DeliveryRejectedException(String message) {
        super(message);
    }
}
