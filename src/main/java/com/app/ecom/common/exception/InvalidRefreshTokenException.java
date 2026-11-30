package com.app.ecom.common.exception;

public class InvalidRefreshTokenException extends RuntimeException {

    public InvalidRefreshTokenException() {
        super("Session expired. Please sign in again.");
    }
}
