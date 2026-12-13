package com.app.meridian.classroom.services;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import com.app.meridian.classroom.ClassRoom;
import com.app.meridian.classroom.ClassRoomRepository;
import com.app.meridian.classroom.dto.ClassRoomSearchCriteria;
import com.app.meridian.exceptions.BadRequestException;
import jakarta.persistence.criteria.Expression;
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
public class SearchClasses {

    private static final Set<String> SORTABLE = Set.of("id", "createdAt", "updatedAt", "name", "level", "arm");
    /** Sortable paths that live on a related row, ordered inside the query. */
    private static final Set<String> RELATED_SORTABLE = Set.of();
    /** The frontend sorts by the leaf name (fullName), which maps to user.fullName. */
    private static final Map<String, String> RELATED_SORT_ALIASES = Map.of();

    private final ClassRoomRepository classRoomRepository;

    @Transactional(readOnly = true)
    public Page<ClassRoom> search(ClassRoomSearchCriteria criteria) {
        Sort.Direction direction = "asc".equalsIgnoreCase(criteria.getSortDirection())
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        String sortBy = resolveSort(criteria.getSortBy());
        int size = Math.min(Math.max(criteria.getLimit(), 1), 200);
        int index = Math.max(criteria.getPage() - 1, 0);
        Pageable pageable = RELATED_SORTABLE.contains(sortBy)
                ? PageRequest.of(index, size)
                : PageRequest.of(index, size, Sort.by(direction, sortBy));
        return classRoomRepository.findAll(matching(criteria, sortBy, direction), pageable);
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

    private Specification<ClassRoom> matching(ClassRoomSearchCriteria criteria, String sortBy,
            Sort.Direction direction) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (criteria.getSearch() != null && !criteria.getSearch().isBlank()) {
                String needle = "%" + criteria.getSearch().trim().toLowerCase() + "%";
                Expression<String> compactName = cb.function("replace", String.class,
                        cb.lower(root.get("name")), cb.literal(" "), cb.literal(""));
                Expression<String> normalizedArm = cb.function("replace", String.class,
                        cb.lower(cb.coalesce(root.get("arm"), "")), cb.literal(" "), cb.literal(""));
                Expression<String> compactNameAndArm = cb.concat(compactName, normalizedArm);
                // Avoid appending an arm that is already part of the stored name,
                // e.g. name="JSS1 F" and arm="F" must remain JSS1F, not JSS1FF.
                Predicate armNotAlreadyInName = cb.not(cb.like(compactName,
                        cb.concat(cb.literal("%"), normalizedArm)));
                predicates.add(cb.or(
                        cb.like(compactName, needle),
                        cb.and(armNotAlreadyInName, cb.like(compactNameAndArm, needle)),
                        cb.like(cb.lower(root.get("name")), needle),
                        cb.like(normalizedArm, needle)));
            }
            if (criteria.getLevel() != null) {
                predicates.add(cb.equal(root.get("level"), criteria.getLevel()));
            }
            if (criteria.getDepartmentId() != null) {
                predicates.add(cb.equal(root.get("department").get("id"), criteria.getDepartmentId()));
            }
            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
