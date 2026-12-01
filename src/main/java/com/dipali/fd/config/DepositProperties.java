package com.dipali.fd.config;

import java.math.BigDecimal;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "deposit")
public record DepositProperties(BigDecimal minAmount) {
}
