package com.dipali.fd.error;

/** The bank says this transactionRef was already processed (409). */
public class BankDuplicateException extends RuntimeException {

    public BankDuplicateException(String transactionRef) {
        super("Bank already has " + transactionRef);
    }
}
