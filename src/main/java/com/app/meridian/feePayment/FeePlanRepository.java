package com.app.meridian.feePayment;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeePlanRepository extends JpaRepository<FeePlan, Long> {

    Optional<FeePlan> findByStudentIdAndTermId(Long studentId, Long termId);

    List<FeePlan> findByTermId(Long termId);
}
