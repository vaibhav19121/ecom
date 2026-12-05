package com.app.ecom.storage;

/** Where uploaded images are kept. The bean only exists when a bucket is configured (app.images.bucket). */
public interface ImageStore {

    /** Stores the bytes under {@code objectName} and returns the public URL to show the image. */
    String put(String objectName, String contentType, byte[] data);
}
