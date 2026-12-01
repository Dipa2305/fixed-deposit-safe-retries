package com.dipali.fd.connector.dto;

/** What the bank answers for create and status checks. */
public record BankFdResponse(
        String transactionRef,
        String status,
        String fdAccountNumber,
        String reason) {
}
