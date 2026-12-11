package com.app.meridian.media.storage;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.media.CloudinaryProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.extern.slf4j.Slf4j;

/**
 * Uploads to Cloudinary's REST API directly, with no SDK on the classpath.
 *
 * <p>Each upload is <em>signed</em>: the parameters the API will receive (folder, timestamp) are
 * sorted, joined with {@code &}, the API secret is appended, and the SHA-1 of that string is sent
 * alongside the API key. That is why the secret never leaves the server — the browser only ever
 * sees the finished {@code secure_url}.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "meridian.cloudinary.enabled", havingValue = "true")
public class CloudinaryImageStorage implements ImageStorage {

    private final CloudinaryProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public CloudinaryImageStorage(CloudinaryProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        if (!properties.configured()) {
            log.warn("meridian.cloudinary.enabled is true but cloud-name/api-key/api-secret are blank — "
                    + "uploads will fail until they are filled in");
        }
    }

    @Override
    public StoredImage store(byte[] bytes, String format, String name, int width, int height) {
        long timestamp = Instant.now().getEpochSecond();

        Map<String, String> signed = new LinkedHashMap<>();
        signed.put("folder", folder());
        signed.put("public_id", name);
        signed.put("timestamp", String.valueOf(timestamp));

        String boundary = "----Meridian" + Long.toHexString(System.nanoTime());
        ByteArrayOutputStream body = new ByteArrayOutputStream(bytes.length + 1024);
        text(body, boundary, "api_key", properties.apiKey());
        signed.forEach((key, value) -> text(body, boundary, key, value));
        text(body, boundary, "signature", signature(signed));
        file(body, boundary, name + "." + format, format, bytes);
        write(body, ("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        String endpoint = properties.apiBaseUrl() + "/v1_1/" + properties.cloudName() + "/image/upload";
        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (Exception ex) {
            throw new BadRequestException("Could not reach Cloudinary: " + ex.getMessage());
        }
        if (response.statusCode() >= 300) {
            throw new BadRequestException("Cloudinary rejected the upload: " + messageOf(response.body()));
        }
        try {
            JsonNode json = objectMapper.readTree(response.body());
            return new StoredImage(
                    json.path("secure_url").asText(),
                    json.path("public_id").asText(null),
                    json.path("width").asInt(width),
                    json.path("height").asInt(height),
                    json.path("bytes").asLong(bytes.length),
                    json.path("format").asText(format));
        } catch (Exception ex) {
            throw new BadRequestException("Cloudinary answered something that is not JSON");
        }
    }

    private String folder() {
        String folder = properties.folder();
        return folder == null || folder.isBlank() ? "meridian" : folder;
    }

    /** SHA-1 over {@code key=value&…} plus the API secret, as Cloudinary's signing rules require. */
    private String signature(Map<String, String> signed) {
        StringBuilder joined = new StringBuilder();
        signed.entrySet().stream()
                .filter(entry -> entry.getValue() != null && !entry.getValue().isBlank())
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> {
                    if (joined.length() > 0) {
                        joined.append('&');
                    }
                    joined.append(entry.getKey()).append('=').append(entry.getValue());
                });
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] hash = digest.digest(
                    (joined + properties.apiSecret()).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-1 is not available", ex);
        }
    }

    private void text(ByteArrayOutputStream out, String boundary, String name, String value) {
        if (value == null) {
            return;
        }
        write(out, ("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name
                + "\"\r\n\r\n" + value + "\r\n").getBytes(StandardCharsets.UTF_8));
    }

    private void file(ByteArrayOutputStream out, String boundary, String filename, String format,
            byte[] bytes) {
        String contentType = "png".equalsIgnoreCase(format) ? "image/png" : "image/jpeg";
        write(out, ("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\""
                + filename + "\"\r\nContent-Type: " + contentType + "\r\n\r\n")
                .getBytes(StandardCharsets.UTF_8));
        write(out, bytes);
        write(out, "\r\n".getBytes(StandardCharsets.UTF_8));
    }

    private void write(ByteArrayOutputStream out, byte[] bytes) {
        out.write(bytes, 0, bytes.length);
    }

    private String messageOf(String body) {
        try {
            return objectMapper.readTree(body).path("error").path("message").asText(body);
        } catch (Exception ex) {
            return body == null || body.isBlank() ? "unknown error" : body;
        }
    }
}
