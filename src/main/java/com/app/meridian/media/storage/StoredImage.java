package com.app.meridian.media.storage;

/**
 * What a storage backend hands back once a picture is stored.
 *
 * @param url      absolute URL for Cloudinary, {@code /uploads/…} for the local backend
 * @param publicId the provider's id, useful for deleting the old picture later (null locally)
 * @param width    width of the stored image, in pixels
 * @param height   height of the stored image, in pixels
 * @param bytes    size of the stored image
 * @param format   {@code jpg} or {@code png}
 */
public record StoredImage(String url, String publicId, int width, int height, long bytes,
        String format) {
}
