package com.app.meridian.enrollment.services;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.academicSession.AcademicSession;
import com.app.meridian.classroom.ClassRoom;
import com.app.meridian.enrollment.Enrollment;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.enrollment.dto.PromoteRequestDTO;
import com.app.meridian.auditLog.services.AuditTrail;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.student.Student;
import com.app.meridian.student.StudentRepository;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;
import com.app.meridian.subjectChoice.SubjectChoiceService;
import com.app.meridian.notification.enums.NotificationType;
import com.app.meridian.notification.services.Notifier;

import lombok.RequiredArgsConstructor;

/** Bulk end-of-session promotion. Students already enrolled in the target session are skipped. */
@Service
@RequiredArgsConstructor
public class PromoteStudents {

    private final EntityResolver entityResolver;
    private final EnrollmentRepository enrollmentRepository;
    private final StudentRepository studentRepository;
    private final AuditTrail auditTrail;
    private final SubjectChoiceService subjectChoiceService;
    private final Notifier notifier;

    @Transactional
    public List<Long> promote(PromoteRequestDTO request) {
        ValidationUtils.requireNonNull(request, "Request body");
        ValidationUtils.requireNonNull(request.fromSessionId(), "Source session");
        ValidationUtils.requireNonNull(request.fromClassId(), "Source class");
        ValidationUtils.requireNonNull(request.toSessionId(), "Target session");
        ValidationUtils.requireNonNull(request.toClassId(), "Target class");
        ValidationUtils.requireNotEmpty(request.studentIds(), "Student ids");
        if (request.fromSessionId().equals(request.toSessionId())) {
            throw new BadRequestException("Promotion or repetition must target a different academic session");
        }
        AcademicSession toSession = entityResolver.resolveAcademicSession(request.toSessionId());
        ClassRoom fromClass = entityResolver.resolveClassRoom(request.fromClassId());
        ClassRoom toClass = entityResolver.resolveClassRoom(request.toClassId());
        List<Long> promoted = new ArrayList<>();
        for (Long studentId : request.studentIds()) {
            Student student = entityResolver.resolveStudent(studentId);
            Enrollment sourceEnrollment = enrollmentRepository.findByStudentIdAndSessionId(student.getId(), request.fromSessionId())
                    .orElseThrow(() -> new BadRequestException(student.getUser().getFullName() + " is not enrolled in the selected source session"));
            if (!sourceEnrollment.getClassRoom().getId().equals(fromClass.getId())) {
                throw new BadRequestException(student.getUser().getFullName() + " is not enrolled in the selected source class");
            }
            if (enrollmentRepository.findByStudentIdAndSessionId(student.getId(), toSession.getId()).isPresent()) {
                continue;
            }
            Enrollment enrollment = new Enrollment();
            enrollment.setStudent(student);
            enrollment.setClassRoom(toClass);
            enrollment.setSession(toSession);
            enrollment.setEnrolledOn(LocalDate.now());
            enrollmentRepository.save(enrollment);
            subjectChoiceService.addCompulsoryForEnrollment(enrollment);
            if (Boolean.TRUE.equals(toSession.getIsCurrent())) {
                student.setCurrentClass(toClass);
                studentRepository.save(student);
            }
            promoted.add(student.getId());
        }
        if (promoted.isEmpty()) {
            throw new BadRequestException("None of those students needed promoting");
        }
        boolean repeating = fromClass.getId().equals(toClass.getId());
        if (toClass.getFormTeacher() != null) {
            notifier.send(toClass.getFormTeacher().getUser(), NotificationType.STUDENTS_PROMOTED,
                    promoted.size() + (promoted.size() == 1 ? " student joins " : " students join ") + toClass.getName(),
                    promoted.size() + (repeating ? " student(s) repeating in " : " student(s) promoted from "
                            + fromClass.getName() + " to ") + toClass.getName() + " for the "
                            + toSession.getLabel() + " session.",
                    "/teacher/students");
        }
        auditTrail.record(repeating ? "STUDENTS_REPEATED" : "STUDENTS_PROMOTED", "Enrollment", null,
                promoted.size() + (repeating ? " student(s) repeated in " : " student(s) promoted to ") + toClass.getName());
        return promoted;
    }
}
