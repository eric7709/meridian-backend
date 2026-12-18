package com.app.meridian.feePayment.dto;

import java.math.BigDecimal;
import com.app.meridian.classroom.enums.Level;

/** One line of the fee schedule. An empty or zero amount removes the fee for that level. */
public record FeeStructureItemDTO(Level level, BigDecimal amount) {
}
