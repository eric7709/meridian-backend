package com.app.meridian.enrollment.services;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import com.app.meridian.enrollment.Enrollment;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.enrollment.dto.EnrollmentSearchCriteria;
import com.app.meridian.exceptions.BadRequestException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Page-and-filter listing shared by every list screen. */
@Service
@RequiredArgsConstructor
public class SearchEnrollments {

    private static final Set<String> SORTABLE = Set.of("id", "createdAt", "updatedAt", "enrolledOn");
    /** Sortable paths that live on a related row, ordered inside the query. */
    private static final Set<String> RELATED_SORTABLE = Set.of();
    /** The frontend sorts by the leaf name (fullName), which maps to user.fullName. */
    private static final Map<String, String> RELATED_SORT_ALIASES = Map.of();

    private final EnrollmentRepository enrollmentRepository;
    private final com.app.meridian.utils.AccessScope accessScope;

    @Transactional(readOnly = true)
    public Page<Enrollment> search(EnrollmentSearchCriteria criteria) {
        Sort.Direction direction = "asc".equalsIgnoreCase(criteria.getSortDirection())
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        String sortBy = resolveSort(criteria.getSortBy());
        int size = Math.min(Math.max(criteria.getLimit(), 1), 200);
        int index = Math.max(criteria.getPage() - 1, 0);
        Pageable pageable = RELATED_SORTABLE.contains(sortBy)
                ? PageRequest.of(index, size)
                : PageRequest.of(index, size, Sort.by(direction, sortBy));
        return enrollmentRepository.findAll(matching(criteria, sortBy, direction, accessScope.classIdsOrNull()), pageable);
    }

    /** A typo in sortBy is a client bug: say so instead of silently sorting by id. */
    private String resolveSort(String requested) {
        if (requested == null || requested.isBlank()) {
            return "id";
        }
        if (!SORTABLE.contains(requested) && !RELATED_SORTABLE.contains(requested)
                && !RELATED_SORT_ALIASES.containsKey(requested)) {
            throw new BadRequestException("Unknown sort field '" + requested
                    + "'. Sortable: " + new TreeSet<>(SORTABLE) + " or "
                    + new TreeSet<>(RELATED_SORT_ALIASES.keySet()));
        }
        return RELATED_SORT_ALIASES.getOrDefault(requested, requested);
    }

    private Specification<Enrollment> matching(EnrollmentSearchCriteria criteria, String sortBy,
            Sort.Direction direction, java.util.Set<Long> scope) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (scope != null) {
                predicates.add(scope.isEmpty() ? cb.disjunction() : root.get("classRoom").get("id").in(scope));
            }
            if (criteria.getMinEnrolledOn() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("enrolledOn"), criteria.getMinEnrolledOn()));
            }
            if (criteria.getMaxEnrolledOn() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("enrolledOn"), criteria.getMaxEnrolledOn()));
            }
            if (criteria.getClassId() != null) {
                predicates.add(cb.equal(root.get("classRoom").get("id"), criteria.getClassId()));
            }
            if (criteria.getSessionId() != null) {
                predicates.add(cb.equal(root.get("session").get("id"), criteria.getSessionId()));
            }
            if (criteria.getSearch() != null && !criteria.getSearch().isBlank()) {
                String search = "%" + criteria.getSearch().trim().toLowerCase() + "%";
                var student = root.join("student");
                var user = student.join("user");
                predicates.add(cb.or(
                        cb.like(cb.lower(user.get("fullName")), search),
                        cb.like(cb.lower(student.get("studentNo")), search)));
            }
            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
