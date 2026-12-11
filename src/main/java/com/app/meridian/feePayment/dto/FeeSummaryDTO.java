package com.app.meridian.feePayment.dto;

import java.math.BigDecimal;

/**
 * The four boxes on Fee Management, plus the money behind them.
 *
 * <p>{@code collected}, {@code payments} follow every filter (term, session, class, payment dates).
 * {@code studentsPaid} (settled in full), {@code studentsPartPaid}, {@code studentsUnpaid} (still
 * owing: part-paid plus nothing paid), {@code expected} and {@code outstanding} need a term and only
 * follow term and class, because a balance does not depend on which day a payment was made.
 * Without a term, {@code studentsPaid} is simply the number of students who have paid anything and
 * the balance fields are absent.
 */
public record FeeSummaryDTO(
        Long termId,
        BigDecimal collected,
        long payments,
        long studentsPaid,
        Long studentsPartPaid,
        Long studentsUnpaid,
        BigDecimal expected,
        BigDecimal outstanding,
        Long studentsWithoutFee) {
}
