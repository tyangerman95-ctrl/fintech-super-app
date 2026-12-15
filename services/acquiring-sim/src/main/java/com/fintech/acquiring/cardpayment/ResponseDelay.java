package com.fintech.acquiring.cardpayment;

import org.springframework.stereotype.Component;

@Component
class ResponseDelay {

    private final SimulationProperties simulation;

    ResponseDelay(SimulationProperties simulation) {
        this.simulation = simulation;
    }

    void apply(String cardToken) {
        if (CardToken.of(cardToken) != CardToken.TIMEOUT) {
            return;
        }
        try {
            Thread.sleep(simulation.responseDelay());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
