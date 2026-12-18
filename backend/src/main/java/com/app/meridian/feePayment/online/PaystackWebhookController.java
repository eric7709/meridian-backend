package com.app.meridian.feePayment.online;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.app.meridian.feePayment.services.OnlineFeePayments;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Paystack tells us about a payment here even if the student closes the browser before coming back.
 * The route is public, so the signature (HMAC-SHA512 of the raw body with our secret key) is the only
 * thing that makes a call genuine; the payment is also re-verified with Paystack before it is recorded.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/meridian/fees/paystack")
public class PaystackWebhookController {

    private final PaystackClient paystack;
    private final OnlineFeePayments onlineFeePayments;
    private final ObjectMapper json = new ObjectMapper();

    @PostMapping("/webhook")
    public ResponseEntity<Void> webhook(@RequestBody String body,
            @RequestHeader(value = "x-paystack-signature", required = false) String signature) {
        if (!paystack.configured() || signature == null || !validSignature(body, signature)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        try {
            JsonNode event = json.readTree(body);
            if ("charge.success".equals(event.path("event").asText())) {
                onlineFeePayments.settleFromWebhook(event.path("data").path("reference").asText());
            }
        } catch (Exception e) {
            log.error("Could not process a Paystack webhook", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build(); // Paystack retries
        }
        return ResponseEntity.ok().build();
    }

    private boolean validSignature(String body, String signature) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(paystack.secretKey().getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            String expected = HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
            return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                    signature.toLowerCase().getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            return false;
        }
    }
}
