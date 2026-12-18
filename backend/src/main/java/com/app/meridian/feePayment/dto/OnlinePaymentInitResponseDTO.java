package com.app.meridian.feePayment.dto;

/** Send the browser to {@code authorizationUrl}; Paystack brings the student back to the callback page. */
public record OnlinePaymentInitResponseDTO(String authorizationUrl, String reference) {
}
