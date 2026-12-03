package com.app.ecom.common.exception;

/** The caller is over a rate limit (429). */
public class TooManyRequestsException extends RuntimeException {

    public TooManyRequestsException(String message) {
        super(message);
    }
}
