package com.fintech.marketplace.order;

class StepRefusedException extends RuntimeException {

    StepRefusedException(String message) {
        super(message);
    }
}
