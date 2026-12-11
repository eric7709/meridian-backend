package com.app.meridian;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.media.CloudinaryProperties;
import com.app.meridian.media.storage.CloudinaryImageStorage;
import com.app.meridian.media.storage.StoredImage;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Exercises the Cloudinary client against a stub that speaks the same protocol: it checks the
 * multipart fields, recomputes the signature from what arrived, and answers with Cloudinary's JSON
 * shape. This is the part that cannot be covered by an upload test on local disk — the signing — and
 * it is where a wrong parameter order would show up as "Invalid Signature" in production.
 */
class CloudinaryStorageTest {

    private static final String API_KEY = "123456789012345";
    private static final String API_SECRET = "not-a-real-secret";
    private static final String CLOUD = "meridian-test";

    private HttpServer server;
    private final AtomicReference<String> receivedBody = new AtomicReference<>();
    private final AtomicReference<String> receivedPath = new AtomicReference<>();
    private volatile int status = 200;
    private volatile String responseBody = """
            {"secure_url":"https://res.cloudinary.com/meridian-test/image/upload/v1/meridian/avatar-x.jpg",
             "public_id":"meridian/avatar-x","width":1200,"height":900,"bytes":41234,"format":"jpg"}
            """;

    @BeforeEach
    void startStub() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
    }

    @AfterEach
    void stopStub() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        receivedPath.set(exchange.getRequestURI().getPath());
        receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        byte[] out = responseBody.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, out.length);
        exchange.getResponseBody().write(out);
        exchange.close();
    }

    @Test
    void theUploadIsSignedTheWayCloudinaryRequires() {
        StoredImage stored = client().store(new byte[] {1, 2, 3}, "jpg", "avatar-x", 1200, 900);

        // the path the real API expects
        assertThat(receivedPath.get()).isEqualTo("/v1_1/" + CLOUD + "/image/upload");

        String body = receivedBody.get();
        String timestamp = field(body, "timestamp");
        assertThat(field(body, "api_key")).isEqualTo(API_KEY);
        assertThat(field(body, "folder")).isEqualTo("meridian");
        assertThat(field(body, "public_id")).isEqualTo("avatar-x");
        assertThat(field(body, "signature")).isEqualTo(
                sha1("folder=meridian&public_id=avatar-x&timestamp=" + timestamp + API_SECRET));
        assertThat(body).contains("name=\"file\"; filename=\"avatar-x.jpg\"")
                .contains("Content-Type: image/jpeg");

        // and the answer is read back
        assertThat(stored.url()).startsWith("https://res.cloudinary.com/");
        assertThat(stored.publicId()).isEqualTo("meridian/avatar-x");
        assertThat(stored.width()).isEqualTo(1200);
        assertThat(stored.bytes()).isEqualTo(41234);
    }

    @Test
    void aRejectionBecomesTheProvidersOwnMessage() {
        status = 401;
        responseBody = """
                {"error":{"message":"Invalid Signature abc. String to sign - 'folder=meridian'."}}
                """;

        assertThatThrownBy(() -> client().store(new byte[] {1}, "png", "logo-x", 10, 10))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cloudinary rejected the upload")
                .hasMessageContaining("Invalid Signature");
    }

    private CloudinaryImageStorage client() {
        CloudinaryProperties properties = new CloudinaryProperties(true, CLOUD, API_KEY, API_SECRET,
                "meridian", "http://127.0.0.1:" + server.getAddress().getPort());
        return new CloudinaryImageStorage(properties, new ObjectMapper());
    }

    /** Pulls a plain multipart text field out of the raw body. */
    private String field(String body, String name) {
        String marker = "name=\"" + name + "\"";
        int start = body.indexOf(marker);
        if (start < 0) {
            return null;
        }
        int valueStart = body.indexOf("\r\n\r\n", start) + 4;
        int valueEnd = body.indexOf("\r\n--", valueStart);
        return body.substring(valueStart, valueEnd);
    }

    private String sha1(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-1").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
