package com.app.meridian.feePayment.dto;

import java.math.BigDecimal;

public record FeeStructureResponseDTO(Long id, Long termId, String level, BigDecimal amount) {
}
