package com.app.meridian.student;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface StudentRepository extends JpaRepository<Student, Long>, JpaSpecificationExecutor<Student> {

    boolean existsByStudentNoIgnoreCase(String value);
    boolean existsByStudentNoIgnoreCaseAndIdNot(String value, Long id);
    Optional<Student> findByStudentNoIgnoreCase(String value);
    Optional<Student> findByUserId(Long userId);
    Optional<Student> findTopByStudentNoStartingWithOrderByStudentNoDesc(String prefix);

    /**
     * The highest admission number of the given length that starts with the prefix, across ALL branches.
     * Admission numbers are unique school-wide, but the branch filter hides other branches' students from
     * the derived query above, so a new branch would restart a department's serials at 001 and collide.
     * Native SQL is not filtered.
     */
    @Query(value = "select max(student_no) from students where student_no like concat(:prefix, '%') "
            + "and length(student_no) = :length", nativeQuery = true)
    Optional<String> highestStudentNoInAnyBranch(@Param("prefix") String prefix, @Param("length") int length);

    /** Row lock: payments for the same student are settled one after the other, never side by side. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Student s where s.id = :id")
    Optional<Student> lockById(@Param("id") Long id);

}
