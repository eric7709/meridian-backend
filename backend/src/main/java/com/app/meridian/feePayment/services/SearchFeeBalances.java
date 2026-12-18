package com.app.meridian.feePayment.services;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.common.PageResponse;
import com.app.meridian.feePayment.dto.FeeBalanceDTO;
import com.app.meridian.schoolSettings.services.ModuleGate;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

/** "Who owes what" for a term: paged, filterable by class, status and name / admission number. */
@Service
@RequiredArgsConstructor
public class SearchFeeBalances {

    private final ModuleGate moduleGate;
    private final EntityResolver entityResolver;
    private final FeeBalances feeBalances;

    @Transactional(readOnly = true)
    public PageResponse<FeeBalanceDTO> search(Long termId, Long classId, String status, String search,
            int page, int limit) {
        moduleGate.requireFees();
        ValidationUtils.requireNonNull(termId, "Term");
        String needle = search == null || search.isBlank() ? null : search.trim().toLowerCase();
        List<FeeBalanceDTO> matching = feeBalances.forTerm(entityResolver.resolveTerm(termId), classId).stream()
                .filter(row -> status == null || status.isBlank() || row.status().equalsIgnoreCase(status))
                .filter(row -> needle == null
                        || row.studentName().toLowerCase().contains(needle)
                        || (row.studentNo() != null && row.studentNo().toLowerCase().contains(needle)))
                .toList();
        int size = Math.min(Math.max(limit, 1), 200);
        int index = Math.max(page - 1, 0);
        int from = Math.min(index * size, matching.size());
        int to = Math.min(from + size, matching.size());
        int totalPages = (int) Math.ceil(matching.size() / (double) size);
        return new PageResponse<>(matching.subList(from, to), index + 1, size, matching.size(), totalPages);
    }
}
