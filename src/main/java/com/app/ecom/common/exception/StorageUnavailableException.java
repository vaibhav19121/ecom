package com.app.ecom.common.exception;

/** File storage isn't configured on this server, or the storage service failed. Returned as 503. */
public class StorageUnavailableException extends RuntimeException {

    public StorageUnavailableException(String message) {
        super(message);
    }
}
