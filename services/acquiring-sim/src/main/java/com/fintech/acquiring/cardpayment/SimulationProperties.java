package com.fintech.acquiring.cardpayment;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("acquiring.simulation")
record SimulationProperties(Duration settlementDelay, Duration responseDelay) {
}
