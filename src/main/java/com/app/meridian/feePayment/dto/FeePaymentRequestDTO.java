package com.app.meridian.feePayment.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
/** Payload accepted by create and update. Update only applies non-null fields.
 * {@code instalments} (1, 2 or 3) is the payment plan; it is only read on a student's first payment of a term. */
public record FeePaymentRequestDTO(BigDecimal amount, LocalDate paidOn, String reference, Long studentId, Long termId,
        Integer instalments) {
}
