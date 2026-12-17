package com.app.meridian.announcement.services;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import com.app.meridian.announcement.Announcement;
import com.app.meridian.announcement.AnnouncementRepository;
import com.app.meridian.announcement.dto.AnnouncementSearchCriteria;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.announcement.enums.AnnouncementAudience;
import com.app.meridian.security.SecurityUtils;
import com.app.meridian.user.User;
import com.app.meridian.user.enums.Role;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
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
public class SearchAnnouncements {

    private static final Set<String> SORTABLE = Set.of("id", "createdAt", "updatedAt", "title", "content", "audience", "eventAt");
    /** Sortable paths that live on a related row, ordered inside the query. */
    private static final Set<String> RELATED_SORTABLE = Set.of();
    /** The frontend sorts by the leaf name (fullName), which maps to user.fullName. */
    private static final Map<String, String> RELATED_SORT_ALIASES = Map.of();

    private final AnnouncementRepository announcementRepository;
    private final StudentLeaders studentLeaders;

    @Transactional(readOnly = true)
    public Page<Announcement> search(AnnouncementSearchCriteria criteria) {
        Sort.Direction direction = "asc".equalsIgnoreCase(criteria.getSortDirection())
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        String sortBy = resolveSort(criteria.getSortBy());
        int size = Math.min(Math.max(criteria.getLimit(), 1), 200);
        int index = Math.max(criteria.getPage() - 1, 0);
        Pageable pageable = RELATED_SORTABLE.contains(sortBy)
                ? PageRequest.of(index, size)
                : PageRequest.of(index, size, Sort.by(direction, sortBy));
        return announcementRepository.findAll(matching(criteria, sortBy, direction), pageable);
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

    private Specification<Announcement> matching(AnnouncementSearchCriteria criteria, String sortBy,
            Sort.Direction direction) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (criteria.getSearch() != null && !criteria.getSearch().isBlank()) {
                String needle = "%" + criteria.getSearch().trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), needle),
                        cb.like(cb.lower(root.get("content")), needle)));
            }
            if (criteria.getAudience() != null) {
                predicates.add(cb.equal(root.get("audience"), criteria.getAudience()));
            }
            if (criteria.getMinEventAt() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("eventAt"), criteria.getMinEventAt()));
            }
            if (criteria.getMaxEventAt() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("eventAt"), criteria.getMaxEventAt()));
            }
            if (!SecurityUtils.isAdmin()) {
                // Non-admins only ever see what the feed would show them.
                List<AnnouncementAudience> visible = new ArrayList<>(List.of(AnnouncementAudience.ALL));
                if (SecurityUtils.role() == Role.TEACHER) {
                    visible.add(AnnouncementAudience.TEACHER);
                } else if (SecurityUtils.role() == Role.STUDENT) {
                    visible.add(AnnouncementAudience.STUDENT);
                    visible.addAll(studentLeaders.audiencesOf(SecurityUtils.userId()));
                }
                Subquery<Long> addressed = query.subquery(Long.class);
                Root<Announcement> other = addressed.from(Announcement.class);
                addressed.select(other.get("id")).where(
                        cb.equal(other.get("id"), root.get("id")),
                        cb.equal(other.join("recipients").get("id"), SecurityUtils.userId()));
                predicates.add(cb.or(root.get("audience").in(visible),
                        cb.and(cb.equal(root.get("audience"), AnnouncementAudience.SPECIFIC), cb.exists(addressed))));
            }
            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
