package com.app.meridian.enrollment.services;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.enrollment.Enrollment;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.student.services.GetCurrentStudent;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GetStudentEnrollments {

    private final EnrollmentRepository enrollmentRepository;
    private final GetCurrentStudent getCurrentStudent;
    private final com.app.meridian.utils.AccessScope accessScope;

    @Transactional(readOnly = true)
    public List<Enrollment> forStudent(Long studentId) {
        boolean student = com.app.meridian.security.SecurityUtils.principal().isStudent();
        Long target = studentId == null || student ? getCurrentStudent.get().getId() : studentId;
        if (!student && studentId != null) {
            accessScope.requireStudent(studentId);
        }
        return enrollmentRepository.findByStudentIdOrderByEnrolledOnDesc(target);
    }
}
