package com.dipali.fd.api.dto;

import java.math.BigDecimal;

/** BigDecimal so fractional values can be rejected instead of truncated. */
public record CreateDepositRequest(
        String customerRef,
        String sourceAccount,
        BigDecimal amount,
        BigDecimal tenureMonths) {
}
