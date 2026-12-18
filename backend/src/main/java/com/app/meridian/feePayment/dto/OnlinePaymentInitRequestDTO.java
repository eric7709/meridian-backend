package com.app.meridian.feePayment.dto;

import java.math.BigDecimal;

/** A student starts an online payment. {@code termId} defaults to the active term. */
public record OnlinePaymentInitRequestDTO(Long termId, BigDecimal amount, Integer instalments) {
}
