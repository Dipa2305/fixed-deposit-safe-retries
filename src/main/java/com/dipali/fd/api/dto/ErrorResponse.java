package com.dipali.fd.api.dto;

import java.util.List;

/** The one error shape for every error. */
public record ErrorResponse(
        String reasonCode,
        String message,
        RejectType rejectType,
        String transactionRef,
        List<FieldErrorItem> errors) {

    /** SOFT: trying again later can help. HARD: trying again will not help. */
    public enum RejectType {
        SOFT,
        HARD
    }
}
