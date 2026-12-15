package com.fintech.acquiring;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AcquiringSimApplication {

    public static void main(String[] args) {
        SpringApplication.run(AcquiringSimApplication.class, args);
    }
}
