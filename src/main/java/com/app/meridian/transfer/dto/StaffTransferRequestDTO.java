package com.app.meridian.transfer.dto;

import java.util.List;

public record StaffTransferRequestDTO(List<Long> staffIds, Long toBranchId) {
}
