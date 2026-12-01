package com.dipali.fd.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "bank")
public record BankProperties(
        String baseUrl,
        Duration connectTimeout,
        Duration readTimeout,
        CircuitBreaker circuitBreaker) {

    public record CircuitBreaker(int failureThreshold, Duration openDuration) {
    }
}
