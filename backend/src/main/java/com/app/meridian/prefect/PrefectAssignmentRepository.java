package com.app.meridian.prefect;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrefectAssignmentRepository extends JpaRepository<PrefectAssignment, Long> {
    List<PrefectAssignment> findByStudentId(Long studentId);
    List<PrefectAssignment> findByPostId(Long postId);

    void deleteByStudentId(Long studentId);
}
