package com.dipali.fd.service;

import org.springframework.stereotype.Component;

/** Hides an account number except its last 4 digits: 501234567890 -> XXXXXXXX7890. */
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
