package com.app.ecom.common.exception;

import java.util.Map;

/**
 * The request is valid but clashes with the current state (409): a taken email,
 * a slot that was just booked, an order status change that isn't allowed.
 */
public class ConflictException extends RuntimeException {

    private final String code;
    private final Map<String, String> fieldErrors;

    public ConflictException(String message) {
        this(message, null, null);
    }

    public ConflictException(String message, String code) {
        this(message, code, null);
    }

    public ConflictException(String message, String code, Map<String, String> fieldErrors) {
        super(message);
        this.code = code;
        this.fieldErrors = fieldErrors;
    }

    public String getCode() {
        return code;
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
