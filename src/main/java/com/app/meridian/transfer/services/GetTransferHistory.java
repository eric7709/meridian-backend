package com.app.meridian.transfer.services;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.auditLog.AuditLog;
import com.app.meridian.auditLog.AuditLogRepository;
import com.app.meridian.transfer.dto.TransferHistoryDTO;

import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;

/** Past student and staff transfers, newest first. */
@Service
@RequiredArgsConstructor
public class GetTransferHistory {

    /** Matches the summary written by TransferStudents and TransferStaff. */
    private static final Pattern SUMMARY = Pattern.compile("^(.*) transferred from (.*?) to (.*)$");

    private final AuditLogRepository auditLogRepository;

    @Transactional(readOnly = true)
    public Page<TransferHistoryDTO> search(String search, int page, int limit) {
        PageRequest pageable = PageRequest.of(Math.max(page - 1, 0), Math.min(Math.max(limit, 1), 200),
                Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        Specification<AuditLog> transfers = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(root.get("action").in("STUDENT_TRANSFERRED", "STAFF_TRANSFERRED"));
            if (search != null && !search.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("summary")), "%" + search.trim().toLowerCase() + "%"));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return auditLogRepository.findAll(transfers, pageable).map(this::toHistory);
    }

    private TransferHistoryDTO toHistory(AuditLog log) {
        String summary = log.getSummary() == null ? "" : log.getSummary();
        Matcher parts = SUMMARY.matcher(summary);
        boolean parsed = parts.matches();
        return new TransferHistoryDTO(log.getId(), log.getCreatedAt(), log.getEntityType(),
                parsed ? parts.group(1) : summary,
                parsed ? parts.group(2) : null,
                parsed ? parts.group(3) : null,
                log.getActor() == null ? null : log.getActor().getFullName());
    }
}
