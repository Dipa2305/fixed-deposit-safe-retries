package com.dipali.fd.service;

import org.springframework.stereotype.Component;

/** Masks all but the last 4 digits of an account number. */
@Component
public class AccountMasker {

    private static final int VISIBLE = 4;

    public String mask(String account) {
        if (account == null) {
            return null;
        }
        if (account.length() <= VISIBLE) {
            return "X".repeat(account.length());
        }
        int hidden = account.length() - VISIBLE;
        return "X".repeat(hidden) + account.substring(hidden);
    }
}
