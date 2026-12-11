package com.app.meridian.feePayment;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface OnlineFeePaymentRepository extends JpaRepository<OnlineFeePayment, Long> {

    Optional<OnlineFeePayment> findFirstByStudentIdOrderByIdDesc(Long studentId);

    java.util.List<OnlineFeePayment> findTop50ByStatusAndCreatedAtBetweenOrderByCreatedAtDesc(
            OnlineFeePayment.Status status, java.time.LocalDateTime from, java.time.LocalDateTime to);

    /** Row lock, so the browser callback and Paystack's webhook cannot both record the same payment. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from OnlineFeePayment p where p.reference = :reference")
    Optional<OnlineFeePayment> lockByReference(@Param("reference") String reference);
}
