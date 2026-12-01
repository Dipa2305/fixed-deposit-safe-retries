package com.dipali.fd.error;

import java.util.List;

import com.dipali.fd.api.dto.FieldErrorItem;

/** Invalid headers or body. Becomes 400, HARD. */
public class RequestValidationException extends RuntimeException {

    private final transient List<FieldErrorItem> errors;

    public RequestValidationException(List<FieldErrorItem> errors) {
        super("Request validation failed");
        this.errors = List.copyOf(errors);
    }

    public List<FieldErrorItem> getErrors() {
        return errors;
    }
}
