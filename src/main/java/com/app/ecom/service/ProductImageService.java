package com.app.ecom.service;

import com.app.ecom.common.exception.StorageUnavailableException;
import com.app.ecom.storage.ImageStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;

/** Checks an uploaded product photo and stores it under a random name. */
@Service
public class ProductImageService {

    private enum ImageType {
        JPEG("image/jpeg", "jpg"), PNG("image/png", "png"), WEBP("image/webp", "webp");

        final String contentType;
        final String extension;

        ImageType(String contentType, String extension) {
            this.contentType = contentType;
            this.extension = extension;
        }
    }

    private final ObjectProvider<ImageStore> store;
    private final long maxBytes;

    public ProductImageService(ObjectProvider<ImageStore> store, @Value("${app.images.max-bytes:5242880}") long maxBytes) {
        this.store = store;
        this.maxBytes = maxBytes;
    }

    /** Returns the public URL of the stored image. */
    public String upload(MultipartFile file) throws IOException {
        ImageStore imageStore = store.getIfAvailable();
        if (imageStore == null) {
            throw new StorageUnavailableException("Image uploads aren't set up on this server. Paste an image URL instead.");
        }
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Choose an image to upload.");
        if (file.getSize() > maxBytes) {
            throw new IllegalArgumentException("Images can be at most " + maxBytes / (1024 * 1024) + " MB.");
        }

        byte[] data = file.getBytes();
        // Decide the type from the file's first bytes; the browser's Content-Type and file name can be anything.
        ImageType type = detect(data);
        if (type == null) throw new IllegalArgumentException("Use a JPEG, PNG or WebP image.");

        String objectName = "products/" + UUID.randomUUID() + "." + type.extension;
        return imageStore.put(objectName, type.contentType, data);
    }

    static ImageType detect(byte[] d) {
        if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) return ImageType.JPEG;
        if (d.length >= 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G'
            && d[4] == 0x0D && d[5] == 0x0A && d[6] == 0x1A && d[7] == 0x0A) return ImageType.PNG;
        if (d.length >= 12 && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
            && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') return ImageType.WEBP;
        return null;
    }
}
