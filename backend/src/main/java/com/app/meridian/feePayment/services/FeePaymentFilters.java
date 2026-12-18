package com.app.meridian.feePayment.services;

import java.util.ArrayList;
import java.util.List;

import com.app.meridian.feePayment.FeePayment;
import com.app.meridian.feePayment.dto.FeePaymentSearchCriteria;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

/** The one definition of "which payments match these filters", shared by the list and the totals. */
final class FeePaymentFilters {

    private FeePaymentFilters() {
    }

    static List<Predicate> predicates(CriteriaBuilder cb, Root<FeePayment> root, FeePaymentSearchCriteria criteria) {
        List<Predicate> predicates = new ArrayList<>();
        if (criteria.getSearch() != null && !criteria.getSearch().isBlank()) {
            String needle = "%" + criteria.getSearch().trim().toLowerCase() + "%";
            predicates.add(cb.like(cb.lower(root.get("reference")), needle));
        }
        if (criteria.getStudentId() != null) {
            predicates.add(cb.equal(root.get("student").get("id"), criteria.getStudentId()));
        }
        if (criteria.getTermId() != null) {
            predicates.add(cb.equal(root.get("term").get("id"), criteria.getTermId()));
        }
        if (criteria.getSessionId() != null) {
            predicates.add(cb.equal(root.get("term").get("session").get("id"), criteria.getSessionId()));
        }
        if (criteria.getClassId() != null) {
            predicates.add(cb.equal(root.get("student").get("currentClass").get("id"), criteria.getClassId()));
        }
        if (criteria.getMinAmount() != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("amount"), criteria.getMinAmount()));
        }
        if (criteria.getMaxAmount() != null) {
            predicates.add(cb.lessThanOrEqualTo(root.get("amount"), criteria.getMaxAmount()));
        }
        if (criteria.getMinPaidOn() != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("paidOn"), criteria.getMinPaidOn()));
        }
        if (criteria.getMaxPaidOn() != null) {
            predicates.add(cb.lessThanOrEqualTo(root.get("paidOn"), criteria.getMaxPaidOn()));
        }
        return predicates;
    }
}
