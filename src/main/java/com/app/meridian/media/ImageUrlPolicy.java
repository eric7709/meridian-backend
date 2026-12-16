package com.app.meridian.media;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.app.meridian.exceptions.BadRequestException;

/**
 * Decides which picture links the API will store. Photos are uploaded by the frontend straight to
 * Cloudinary and only the resulting link reaches us, so the link must be checked: an https link on a
 * host we trust, of sensible length. Anything else would let a client store an arbitrary address that
 * every admin's browser then loads.
 */
@Component
public class ImageUrlPolicy {

    private static final int MAX_LENGTH = 500;

    private final List<String> allowedHosts;

    public ImageUrlPolicy(@Value("${meridian.media.image-hosts:res.cloudinary.com}") String hosts) {
        this.allowedHosts = Arrays.stream(hosts.split(","))
                .map(host -> host.trim().toLowerCase(Locale.ROOT))
                .filter(host -> !host.isEmpty())
                .toList();
    }

    /** Returns the cleaned link, or {@code null} when none was given (no photo). */
    public String clean(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) {
            return null;
        }
        String value = imageUrl.trim();
        if (value.length() > MAX_LENGTH) {
            throw new BadRequestException("The photo link is too long");
        }
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException e) {
            throw new BadRequestException("The photo link is not a valid URL");
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || host.isEmpty()) {
            throw new BadRequestException("The photo link must be an https URL");
        }
        if (!allowedHosts.contains(host)) {
            throw new BadRequestException("Photos must be uploaded through the school's image storage");
        }
        return value;
    }
}
