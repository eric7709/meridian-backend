package com.app.meridian.feePayment.dto;

import java.math.BigDecimal;

/**
 * One student's fee position for one term.
 *
 * @param expected what the student owes for the term; null when no fee is set for their class level
 * @param plan     1, 2 or 3 payments chosen for the term; null until the first payment
 * @param status   PAID, PART_PAID, UNPAID, or NO_FEE when {@code expected} is null
 */
public record FeeBalanceDTO(
        Long studentId,
        String studentName,
        String studentNo,
        Long classId,
        String className,
        String level,
        Long termId,
        BigDecimal expected,
        BigDecimal paid,
        BigDecimal balance,
        String status,
        Integer plan,
        int paymentsMade) {
}
