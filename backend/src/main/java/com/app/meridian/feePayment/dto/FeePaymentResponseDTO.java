package com.app.meridian.feePayment.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class FeePaymentResponseDTO {

    private Long id;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private BigDecimal amount;
    private LocalDate paidOn;
    private String reference;
    private Long studentId;
    private Long termId;
    private String studentName;
    private String studentNo;
    /** Part-payment detail, filled in by the list endpoints: null when no fee is set for the term. */
    private BigDecimal fee;
    /** The plan the student chose for the term: 1, 2 or 3 payments; null if none was chosen. */
    private Integer plan;
    /** Which payment this is for the term (1 = first), by payment date. */
    private Integer instalmentNo;
    /** What is still owed after this payment. */
    private BigDecimal balanceAfter;
}
