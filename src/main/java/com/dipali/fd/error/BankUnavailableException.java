package com.dipali.fd.error;

/** The bank is down, failing, or the circuit breaker is open. Becomes 503, SOFT. */
public class BankUnavailableException extends RuntimeException {

    private final String transactionRef;

    public BankUnavailableException(String transactionRef) {
        super("Bank system is unavailable");
        this.transactionRef = transactionRef;
    }

    public String getTransactionRef() {
        return transactionRef;
    }
}
