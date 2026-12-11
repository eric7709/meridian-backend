package com.app.meridian.feePayment.dto;

import java.util.List;

/** The whole fee schedule for a term in one save. */
public record FeeStructureRequestDTO(Long termId, List<FeeStructureItemDTO> items) {
}
