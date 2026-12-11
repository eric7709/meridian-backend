package com.app.meridian.media.storage;

/**
 * Where a compressed image ends up. Two implementations: Cloudinary when it is configured, local
 * disk otherwise — the rest of the app does not care which one is active.
 */
public interface ImageStorage {

    /**
     * @param bytes  already compressed
     * @param format {@code jpg} or {@code png}
     * @param name   a stable, unique name for the object (no extension needed)
     * @param width  width after compression
     * @param height height after compression
     */
    StoredImage store(byte[] bytes, String format, String name, int width, int height);
}
