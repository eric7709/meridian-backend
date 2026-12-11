package com.app.meridian.feePayment;

import java.util.List;
import java.util.Optional;
import com.app.meridian.classroom.enums.Level;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeeStructureRepository extends JpaRepository<FeeStructure, Long> {

    List<FeeStructure> findByTermId(Long termId);

    Optional<FeeStructure> findByTermIdAndLevelAndBranchId(Long termId, Level level, Long branchId);
}
