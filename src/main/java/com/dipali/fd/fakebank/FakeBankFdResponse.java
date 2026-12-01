package com.dipali.fd.fakebank;

/** What the fake bank returns for create and for status checks. */
public record FakeBankFdResponse(
        String transactionRef,
        String status,
        String fdAccountNumber,
        String reason) {

    static FakeBankFdResponse success(String transactionRef, String fdAccountNumber) {
        return new FakeBankFdResponse(transactionRef, "SUCCESS", fdAccountNumber, null);
    }

    static FakeBankFdResponse failed(String transactionRef, String reason) {
        return new FakeBankFdResponse(transactionRef, "FAILED", null, reason);
    }
}
