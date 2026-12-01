package com.dipali.fd.connector.dto;

import java.math.BigDecimal;

/** What we send to the bank's create FD API. */
public record BankFdRequest(
        String transactionRef,
        String customerRef,
        String sourceAccount,
        BigDecimal amount,
        int tenureMonths) {
}
