package com.dipali.fd.api.dto;

/** One validation problem. Never contains the value the caller sent. */
public record FieldErrorItem(String field, String message) {
}
