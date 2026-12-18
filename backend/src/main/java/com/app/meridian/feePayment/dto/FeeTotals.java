package com.app.meridian.feePayment.dto;

import java.math.BigDecimal;

/** What the database adds up for the fees card; the sum is exact (NUMERIC), never a float. */
public record FeeTotals(BigDecimal collected, Long payments, Long students) {

    public FeeTotals {
        collected = collected == null ? BigDecimal.ZERO.setScale(2) : collected;
        payments = payments == null ? 0L : payments;
        students = students == null ? 0L : students;
    }
}
