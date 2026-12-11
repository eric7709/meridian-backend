package com.app.meridian.feePayment;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface FeePaymentRepository extends JpaRepository<FeePayment, Long>, JpaSpecificationExecutor<FeePayment> {

    boolean existsByReferenceIgnoreCase(String value);
    boolean existsByReferenceIgnoreCaseAndIdNot(String value, Long id);
    Optional<FeePayment> findByReferenceIgnoreCase(String value);
    List<FeePayment> findByStudentId(Long studentId);
    List<FeePayment> findByTermId(Long termId);
    @org.springframework.data.jpa.repository.Query("select new com.app.meridian.feePayment.dto.FeeTotals("
            + "sum(p.amount), count(p), count(distinct p.student.id)) from FeePayment p")
    com.app.meridian.feePayment.dto.FeeTotals totalsForAll();

    @org.springframework.data.jpa.repository.Query("select new com.app.meridian.feePayment.dto.FeeTotals("
            + "sum(p.amount), count(p), count(distinct p.student.id)) from FeePayment p where p.term.id = :termId")
    com.app.meridian.feePayment.dto.FeeTotals totalsForTerm(
            @org.springframework.data.repository.query.Param("termId") Long termId);

    List<FeePayment> findByStudentIdAndTermId(Long studentId, Long termId);

    /** {@code [studentId, sum, count]} for every student who has paid anything in the term. */
    @org.springframework.data.jpa.repository.Query(
            "select p.student.id, sum(p.amount), count(p) from FeePayment p where p.term.id = :termId group by p.student.id")
    List<Object[]> sumByStudentForTerm(@org.springframework.data.repository.query.Param("termId") Long termId);

    /** Null when the student has not paid anything in the term. */
    @org.springframework.data.jpa.repository.Query(
            "select sum(p.amount) from FeePayment p where p.student.id = :studentId and p.term.id = :termId")
    java.math.BigDecimal sumForStudentAndTerm(
            @org.springframework.data.repository.query.Param("studentId") Long studentId,
            @org.springframework.data.repository.query.Param("termId") Long termId);

}
