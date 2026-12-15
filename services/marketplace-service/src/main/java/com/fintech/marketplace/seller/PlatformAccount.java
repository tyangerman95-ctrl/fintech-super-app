package com.fintech.marketplace.seller;

import java.util.UUID;

record PlatformAccount(UUID id, String type, String currency) {

    static final String CUSTOMER = "CUSTOMER";
    static final String SYSTEM = "SYSTEM";

    boolean belongsToCustomer() {
        return CUSTOMER.equals(type);
    }
}
