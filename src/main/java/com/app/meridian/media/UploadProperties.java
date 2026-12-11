package com.app.meridian.media;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * Limits and tuning for the image pipeline.
 *
 * @param maxBytes    reject anything bigger before it reaches the worker (5MB, same rule as before)
 * @param maxWidth    downscale to this width, never upscale — 1200px is plenty for a school photo
 * @param jpegQuality 0..1 for the re-encode; 0.8 matches the sharp config this replaced
 */
@ConfigurationProperties(prefix = "meridian.uploads")
public record UploadProperties(
        @DefaultValue("5MB") DataSize maxBytes,
        @DefaultValue("1200") int maxWidth,
        @DefaultValue("0.8") double jpegQuality) {
}
