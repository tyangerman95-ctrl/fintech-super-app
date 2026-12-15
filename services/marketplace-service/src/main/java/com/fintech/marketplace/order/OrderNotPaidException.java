package com.fintech.marketplace.order;

import com.fintech.marketplace.common.DomainException;
import org.springframework.http.HttpStatus;

class OrderNotPaidException extends DomainException {

    OrderNotPaidException(Order order) {
        super(HttpStatus.CONFLICT, "Order " + order.id() + " is " + order.status().view()
                + "; only a PAID order can be confirmed or refunded");
    }
}
