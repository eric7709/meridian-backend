package com.app.meridian.subjectChoice;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface StudentSubjectRegistrationRepository extends JpaRepository<StudentSubjectRegistration, Long> { List<StudentSubjectRegistration> findByEnrollmentId(Long enrollmentId); boolean existsByEnrollmentId(Long enrollmentId); }
