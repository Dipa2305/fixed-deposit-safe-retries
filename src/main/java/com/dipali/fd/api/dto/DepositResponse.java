package com.dipali.fd.api.dto;

/** The one response shape for every deposit outcome. */
public record DepositResponse(
        String transactionRef,
        DepositStatus status,
        String fdAccountNumber,
        String reasonCode,
        String maskedSourceAccount) {
}
