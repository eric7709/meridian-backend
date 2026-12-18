package com.app.meridian.enrollment;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long>, JpaSpecificationExecutor<Enrollment> {

    boolean existsByStudentIdAndSessionId(Long studentId, Long sessionId);
    List<Enrollment> findByStudentIdOrderByEnrolledOnDesc(Long studentId);
    List<Enrollment> findByClassRoomIdAndSessionId(Long classId, Long sessionId);
    Optional<Enrollment> findByStudentIdAndSessionId(Long studentId, Long sessionId);
    List<Enrollment> findBySessionId(Long sessionId);

    List<Enrollment> findByClassRoomIdIn(Collection<Long> classIds);
    long countBySessionId(Long sessionId);

    /**
     * Enrolments per session per gender, in one query — the "Enrollment Trends" chart. Rows come back
     * as {@code [sessionId, Gender, count]} so the caller groups without loading a single entity.
     */
    @Query("""
            select enrollment.session.id, student.gender, count(enrollment)
            from Enrollment enrollment
            join enrollment.student student
            where enrollment.session.id in :sessionIds
            group by enrollment.session.id, student.gender
            """)
    List<Object[]> countBySessionAndGender(@Param("sessionIds") Collection<Long> sessionIds);

}
