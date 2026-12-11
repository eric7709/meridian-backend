package com.app.meridian.media;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Cloudinary credentials. Fill these in when the account exists; until then
 * {@code meridian.cloudinary.enabled} is false and images are stored on local disk, so the whole
 * upload flow works with no account and no network.
 *
 * <p>Unlike the Next.js route this replaces, nothing here is prefixed {@code NEXT_PUBLIC_}: the API
 * secret stays on the server and the browser never talks to Cloudinary.
 *
 * @param enabled   true = upload to Cloudinary, false = local disk under {@code meridian.uploads.directory}
 * @param cloudName the cloud name from the Cloudinary dashboard
 * @param apiKey    public API key
 * @param apiSecret secret used to sign each upload — never ship it to the frontend
 * @param folder    folder inside the cloud, e.g. {@code meridian}
 * @param apiBase   {@code https://api.cloudinary.com}; override for a regional endpoint or a stub
 */
@ConfigurationProperties(prefix = "meridian.cloudinary")
public record CloudinaryProperties(
        @DefaultValue("false") boolean enabled,
        String cloudName,
        String apiKey,
        String apiSecret,
        @DefaultValue("meridian") String folder,
        @DefaultValue("https://api.cloudinary.com") String apiBase) {

    /** True when the switch is on <em>and</em> all three values were actually filled in. */
    public boolean configured() {
        return enabled && notBlank(cloudName) && notBlank(apiKey) && notBlank(apiSecret);
    }

    /** The base URL without a trailing slash, so paths can be appended safely. */
    public String apiBaseUrl() {
        String base = apiBase == null || apiBase.isBlank() ? "https://api.cloudinary.com" : apiBase;
        return base.replaceAll("/+$", "");
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
