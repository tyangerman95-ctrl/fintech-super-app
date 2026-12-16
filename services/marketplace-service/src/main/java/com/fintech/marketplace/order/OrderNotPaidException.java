package com.fintech.marketplace.order;

import com.fintech.marketplace.common.DomainException;
import com.fintech.marketplace.common.ErrorCode;
import org.springframework.http.HttpStatus;

class OrderNotPaidException extends DomainException {

    OrderNotPaidException(Order order) {
        super(HttpStatus.CONFLICT, ErrorCode.ORDER_NOT_PAID, "Order " + order.id() + " is " + order.status().view()
                + "; only a PAID order can be confirmed or refunded");
    }
}
