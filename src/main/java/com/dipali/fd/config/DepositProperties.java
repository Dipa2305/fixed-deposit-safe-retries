package com.dipali.fd.config;

import java.math.BigDecimal;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Business limits for deposits (prefix "deposit"). */
@ConfigurationProperties(prefix = "deposit")
public record DepositProperties(BigDecimal minAmount) {
}
