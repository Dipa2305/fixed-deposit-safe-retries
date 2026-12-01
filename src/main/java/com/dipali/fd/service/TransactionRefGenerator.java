package com.dipali.fd.service;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.stereotype.Component;

/** Derives a deterministic 20-char bank transactionRef from client id and idempotency key. */
@Component
public class TransactionRefGenerator {

    private static final int HEX_CHARS = 18;

    public String generate(String clientId, String idempotencyKey) {
        String name = clientId + ":" + idempotencyKey;
        UUID uuid = UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
        String hex = uuid.toString().replace("-", "");
        return "FD" + hex.substring(0, HEX_CHARS);
    }
}
