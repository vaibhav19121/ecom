package com.app.ecom.common.exception;

import java.util.Map;

/** Validation that runs in a service rather than through @Valid. Answered as 400 with field messages. */
public class RequestValidationException extends RuntimeException {

    private final Map<String, String> fieldErrors;

    public RequestValidationException(String message, Map<String, String> fieldErrors) {
        super(message);
        this.fieldErrors = fieldErrors;
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
