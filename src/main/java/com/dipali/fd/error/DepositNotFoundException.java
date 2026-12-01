package com.dipali.fd.error;

/** The bank has no transaction with this ref. Becomes 404. */
public class DepositNotFoundException extends RuntimeException {

    private final String transactionRef;

    public DepositNotFoundException(String transactionRef) {
        super("Deposit not found");
        this.transactionRef = transactionRef;
    }

    public String getTransactionRef() {
        return transactionRef;
    }
}
