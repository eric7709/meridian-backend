package com.app.meridian.media.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.app.meridian.exceptions.BadRequestException;

import lombok.extern.slf4j.Slf4j;

/**
 * The fallback: writes the picture under {@code meridian.uploads.directory} and serves it from
 * {@code /uploads/**} (see {@code WebMvcConfig}). This is what runs until the Cloudinary values are
 * filled in, and it keeps the API usable offline.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "meridian.cloudinary.enabled", havingValue = "false", matchIfMissing = true)
public class LocalDiskImageStorage implements ImageStorage {

    private final String baseUrl;
    private final Path directory;

    public LocalDiskImageStorage(
            @Value("${meridian.uploads.directory:uploads}") String directory,
            @Value("${meridian.uploads.public-base-url:}") String baseUrl) {
        this.directory = Paths.get(directory);
        this.baseUrl = baseUrl == null ? "" : baseUrl.replaceAll("/+$", "");
    }

    @Override
    public StoredImage store(byte[] bytes, String format, String name, int width, int height) {
        try {
            Files.createDirectories(directory);
            String filename = name + "." + format;
            Files.write(directory.resolve(filename), bytes);
            log.info("Stored {} ({} bytes) on local disk as {}", name, bytes.length, filename);
            return new StoredImage(baseUrl + "/uploads/" + filename, null, width, height,
                    bytes.length, format);
        } catch (IOException ex) {
            throw new BadRequestException("The image could not be stored");
        }
    }
}
