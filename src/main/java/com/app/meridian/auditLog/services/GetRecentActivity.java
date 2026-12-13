package com.app.meridian.auditLog.services;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.auditLog.AuditLog;
import com.app.meridian.auditLog.AuditLogRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GetRecentActivity {

    private final AuditLogRepository auditLogRepository;

    @Transactional(readOnly = true)
    public List<AuditLog> recent() {
        return auditLogRepository.findTop15ByOrderByCreatedAtDesc();
    }

    /** The newest entries inside a day range (both ends inclusive, either may be null). */
    @Transactional(readOnly = true)
    public List<AuditLog> recent(java.time.LocalDate from, java.time.LocalDate to) {
        if (from == null && to == null) {
            return recent();
        }
        java.time.LocalDateTime lo = from != null ? from.atStartOfDay() : java.time.LocalDateTime.of(1900, 1, 1, 0, 0);
        java.time.LocalDateTime hi = to != null
                ? to.plusDays(1).atStartOfDay().minusNanos(1)
                : java.time.LocalDateTime.of(2999, 12, 31, 23, 59);
        return auditLogRepository.findTop15ByCreatedAtBetweenOrderByCreatedAtDesc(lo, hi);
    }
}
