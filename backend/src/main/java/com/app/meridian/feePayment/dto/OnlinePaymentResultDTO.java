package com.app.meridian.feePayment.dto;

import java.math.BigDecimal;

/** @param status SUCCESS, FAILED or PENDING (Paystack has not confirmed it yet) */
public record OnlinePaymentResultDTO(String status, String reference, BigDecimal amount, String message) {
}
