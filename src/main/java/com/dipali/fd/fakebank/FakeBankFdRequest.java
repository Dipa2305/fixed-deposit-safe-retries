package com.dipali.fd.fakebank;

import java.math.BigDecimal;

/** What the fake bank accepts on POST /fake-bank/fd. */
public record FakeBankFdRequest(
        String transactionRef,
        String customerRef,
        String sourceAccount,
        BigDecimal amount,
        Integer tenureMonths) {
}
