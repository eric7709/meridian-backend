package com.app.meridian.student;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface AdmissionSequenceRepository extends JpaRepository<AdmissionSequence, Long> {

    /** Row lock: two registrations in the same department and year can never get the same serial. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from AdmissionSequence s where s.admissionYear = :year and s.departmentCode = :code")
    Optional<AdmissionSequence> lockByYearAndCode(@Param("year") int year, @Param("code") String code);
}
