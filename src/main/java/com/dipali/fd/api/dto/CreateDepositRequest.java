package com.dipali.fd.api.dto;

import java.math.BigDecimal;

/**
 * Body of POST /v1/deposits. Numbers are BigDecimal on purpose, so 25000.5 is not
 * silently turned into 25000 and we can reject it as "not a whole number".
 */
public record CreateDepositRequest(
        String customerRef,
        String sourceAccount,
        BigDecimal amount,
        BigDecimal tenureMonths) {
}
