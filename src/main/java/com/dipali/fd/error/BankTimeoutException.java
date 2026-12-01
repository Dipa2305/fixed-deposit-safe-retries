package com.dipali.fd.error;

/**
 * We sent the create request but did not get an answer in time.
 * The FD may or may not exist, so the service answers PENDING.
 */
public class BankTimeoutException extends RuntimeException {

    public BankTimeoutException(String transactionRef) {
        super("Bank did not answer in time for " + transactionRef);
    }
}
