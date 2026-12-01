package com.dipali.fd.service;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.stereotype.Component;

/**
 * Builds the bank's 20-character transactionRef from the caller and their key.
 * The same client id + key always gives the same ref, which is what makes retries safe.
 */
@Component
public class TransactionRefGenerator {

    private static final int HEX_CHARS = 18;

    public String generate(String clientId, String idempotencyKey) {
        String name = clientId + ":" + idempotencyKey;
        UUID uuid = UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)); // name-based UUID, version 3
        String hex = uuid.toString().replace("-", "");
        return "FD" + hex.substring(0, HEX_CHARS);
    }
}
