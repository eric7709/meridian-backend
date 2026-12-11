package com.app.meridian.feePayment.services;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.feePayment.FeePayment;
import com.app.meridian.feePayment.dto.FeeBalanceDTO;
import com.app.meridian.feePayment.dto.FeePaymentSearchCriteria;
import com.app.meridian.feePayment.dto.FeeSummaryDTO;
import com.app.meridian.feePayment.dto.FeeTotals;
import com.app.meridian.schoolSettings.services.ModuleGate;
import com.app.meridian.utils.EntityResolver;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;

/** The four boxes on Fee Management: collected, recorded, students paid, students unpaid. */
@Service
@RequiredArgsConstructor
public class GetFeeSummary {

    private final ModuleGate moduleGate;
    private final EntityManager entityManager;
    private final EntityResolver entityResolver;
    private final FeeBalances feeBalances;

    /** Used by the dashboard card: one term, no other filter. */
    @Transactional(readOnly = true)
    public FeeSummaryDTO summary(Long termId) {
        FeePaymentSearchCriteria criteria = new FeePaymentSearchCriteria();
        criteria.setTermId(termId);
        return summary(criteria);
    }

    /** The database does the adding (exact decimal sum); no payment rows are loaded. */
    @Transactional(readOnly = true)
    public FeeSummaryDTO summary(FeePaymentSearchCriteria criteria) {
        moduleGate.requireFees();
        FeeTotals totals = totals(criteria);
        if (criteria.getTermId() == null) {
            return new FeeSummaryDTO(null, totals.collected(), totals.payments(), totals.students(),
                    null, null, null, null, null);
        }
        List<FeeBalanceDTO> balances = feeBalances.forTerm(entityResolver.resolveTerm(criteria.getTermId()),
                criteria.getClassId());
        long paid = 0;
        long partPaid = 0;
        long unpaid = 0;
        long noFee = 0;
        BigDecimal expected = BigDecimal.ZERO;
        BigDecimal outstanding = BigDecimal.ZERO;
        for (FeeBalanceDTO balance : balances) {
            switch (balance.status()) {
                case FeeBalances.PAID -> paid++;
                case FeeBalances.PART_PAID -> {
                    partPaid++;
                    unpaid++;
                }
                case FeeBalances.UNPAID -> unpaid++;
                default -> noFee++;
            }
            if (balance.expected() != null) {
                expected = expected.add(balance.expected());
                outstanding = outstanding.add(balance.balance());
            }
        }
        return new FeeSummaryDTO(criteria.getTermId(), totals.collected(), totals.payments(), paid,
                partPaid, unpaid, expected, outstanding, noFee);
    }

    private FeeTotals totals(FeePaymentSearchCriteria criteria) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Object[]> query = cb.createQuery(Object[].class);
        Root<FeePayment> root = query.from(FeePayment.class);
        query.multiselect(cb.sum(root.<BigDecimal>get("amount")), cb.count(root),
                cb.countDistinct(root.get("student").get("id")));
        List<Predicate> predicates = FeePaymentFilters.predicates(cb, root, criteria);
        if (!predicates.isEmpty()) {
            query.where(predicates.toArray(new Predicate[0]));
        }
        Object[] row = entityManager.createQuery(query).getSingleResult();
        return new FeeTotals((BigDecimal) row[0], (Long) row[1], (Long) row[2]);
    }
}
