package com.app.meridian.dashboard.services;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.app.meridian.enrollment.Enrollment;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;

/**
 * Counts over enrolments inside a session and/or an enrolment-date range. Optional filters are built
 * as predicates instead of {@code (:x is null or ...)} JPQL, which PostgreSQL cannot type for dates.
 * The branch filter still applies, so a branch admin only ever counts their own branch.
 */
@Component
@RequiredArgsConstructor
class EnrollmentScopeQueries {

    private final EntityManager entityManager;

    /** Distinct students enrolled inside the scope. */
    long students(Long sessionId, LocalDate from, LocalDate to) {
        return count(sessionId, from, to, false, "student");
    }

    /** Distinct classes that have at least one enrolment inside the scope. */
    long classes(Long sessionId, LocalDate from, LocalDate to) {
        return count(sessionId, from, to, false, "classRoom");
    }

    /** Of those classes, how many still have no form teacher. */
    long classesWithoutFormTeacher(Long sessionId, LocalDate from, LocalDate to) {
        return count(sessionId, from, to, true, "classRoom");
    }

    private long count(Long sessionId, LocalDate from, LocalDate to, boolean noFormTeacher, String distinctAttr) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Long> query = cb.createQuery(Long.class);
        Root<Enrollment> root = query.from(Enrollment.class);
        query.select(cb.countDistinct(root.get(distinctAttr).get("id")));

        List<Predicate> predicates = new ArrayList<>();
        if (sessionId != null) {
            predicates.add(cb.equal(root.get("session").get("id"), sessionId));
        }
        if (from != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.<LocalDate>get("enrolledOn"), from));
        }
        if (to != null) {
            predicates.add(cb.lessThanOrEqualTo(root.<LocalDate>get("enrolledOn"), to));
        }
        if (noFormTeacher) {
            predicates.add(cb.isNull(root.get("classRoom").get("formTeacher")));
        }
        if (!predicates.isEmpty()) {
            query.where(predicates.toArray(new Predicate[0]));
        }
        return entityManager.createQuery(query).getSingleResult();
    }
}
