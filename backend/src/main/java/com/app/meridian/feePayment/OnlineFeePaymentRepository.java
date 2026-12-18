package com.app.meridian.feePayment;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface OnlineFeePaymentRepository extends JpaRepository<OnlineFeePayment, Long> {

    Optional<OnlineFeePayment> findFirstByStudentIdOrderByIdDesc(Long studentId);

    /** The student's checkouts for the term that are in the given state, locked so a webhook cannot settle them meanwhile. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from OnlineFeePayment p where p.student.id = :studentId and p.term.id = :termId and p.status = :status")
    java.util.List<OnlineFeePayment> lockByStudentAndTermAndStatus(@Param("studentId") Long studentId,
            @Param("termId") Long termId, @Param("status") OnlineFeePayment.Status status);

    java.util.List<OnlineFeePayment> findTop50ByStatusAndCreatedAtBetweenOrderByCreatedAtDesc(
            OnlineFeePayment.Status status, java.time.LocalDateTime from, java.time.LocalDateTime to);

    /** Row lock, so the browser callback and Paystack's webhook cannot both record the same payment. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from OnlineFeePayment p where p.reference = :reference")
    Optional<OnlineFeePayment> lockByReference(@Param("reference") String reference);
}
