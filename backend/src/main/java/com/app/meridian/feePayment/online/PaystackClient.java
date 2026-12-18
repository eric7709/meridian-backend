package com.app.meridian.feePayment.online;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.app.meridian.exceptions.BadRequestException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.extern.slf4j.Slf4j;

/** The two Paystack calls we need: start a transaction, and ask what became of one. */
@Slf4j
@Component
public class PaystackClient {

    public record Initialised(String authorizationUrl) {
    }

    /** {@code success} is true only when Paystack says the transaction succeeded. */
    public record Verified(boolean success, String status, BigDecimal amountNaira, String currency) {
    }

    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    @Value("${meridian.paystack.secret-key:}")
    private String secretKey;

    @Value("${meridian.paystack.base-url:https://api.paystack.co}")
    private String baseUrl;

    public boolean configured() {
        return secretKey != null && !secretKey.isBlank();
    }

    public String secretKey() {
        return secretKey;
    }

    public Initialised initialise(String email, BigDecimal amountNaira, String reference, String callbackUrl,
            Map<String, Object> metadata) {
        requireConfigured();
        try {
            String body = json.writeValueAsString(Map.of(
                    "email", email,
                    "amount", toKobo(amountNaira),
                    "currency", "NGN",
                    "reference", reference,
                    "callback_url", callbackUrl,
                    "metadata", metadata));
            JsonNode data = call(HttpRequest.newBuilder(URI.create(baseUrl + "/transaction/initialize"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)));
            return new Initialised(data.path("authorization_url").asText());
        } catch (IOException e) {
            throw new BadRequestException("Could not start the online payment. Please try again.");
        }
    }

    public Verified verify(String reference) {
        requireConfigured();
        JsonNode data = call(HttpRequest.newBuilder(URI.create(baseUrl + "/transaction/verify/" + reference)).GET());
        String status = data.path("status").asText();
        return new Verified("success".equalsIgnoreCase(status), status,
                BigDecimal.valueOf(data.path("amount").asLong()).movePointLeft(2), data.path("currency").asText());
    }

    public static long toKobo(BigDecimal naira) {
        return naira.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact();
    }

    private void requireConfigured() {
        if (!configured()) {
            throw new BadRequestException("Online payment is not set up yet. Please pay at the school.");
        }
    }

    private JsonNode call(HttpRequest.Builder request) {
        try {
            HttpResponse<String> response = http.send(
                    request.header("Authorization", "Bearer " + secretKey).timeout(Duration.ofSeconds(20)).build(),
                    HttpResponse.BodyHandlers.ofString());
            JsonNode root = json.readTree(response.body());
            if (response.statusCode() >= 400 || !root.path("status").asBoolean()) {
                log.warn("Paystack refused the request: {} {}", response.statusCode(), root.path("message").asText());
                throw new BadRequestException("Paystack could not process this payment: " + root.path("message").asText("unknown error"));
            }
            return root.path("data");
        } catch (IOException e) {
            throw new BadRequestException("Could not reach Paystack. Please try again.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BadRequestException("The payment request was interrupted. Please try again.");
        }
    }
}
