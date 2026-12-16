package com.app.meridian.transfer.dto;

import java.util.List;

public record StudentTransferRequestDTO(List<Long> studentIds, Long toBranchId, Long toClassId) {
}
