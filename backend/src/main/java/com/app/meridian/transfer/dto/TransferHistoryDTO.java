package com.app.meridian.transfer.dto;

import java.time.LocalDateTime;

/** One past transfer, read back from the audit log. */
public record TransferHistoryDTO(Long id, LocalDateTime transferredAt, String type, String name,
        String fromBranch, String toBranch, String transferredBy) {
}
