package com.app.meridian.transfer.services;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.academicSession.AcademicSession;
import com.app.meridian.academicSession.AcademicSessionRepository;
import com.app.meridian.auditLog.services.AuditTrail;
import com.app.meridian.branch.Branch;
import com.app.meridian.classroom.ClassRoom;
import com.app.meridian.classroom.ClassRoomRepository;
import com.app.meridian.enrollment.Enrollment;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.prefect.PrefectAssignmentRepository;
import com.app.meridian.student.Student;
import com.app.meridian.student.StudentEvents;
import com.app.meridian.student.utils.StudentMapper;
import com.app.meridian.subjectChoice.StudentSubjectRegistrationRepository;
import com.app.meridian.subjectChoice.SubjectChoiceService;
import com.app.meridian.transfer.dto.StudentTransferRequestDTO;
import com.app.meridian.transfer.dto.TransferResultDTO;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

/** Moves students and their current placement; past records stay attached to the student. All or nothing. */
@Service
@RequiredArgsConstructor
public class TransferStudents {

    private final TransferSupport support;
    private final EntityResolver entityResolver;
    private final ClassRoomRepository classRoomRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AcademicSessionRepository academicSessionRepository;
    private final StudentSubjectRegistrationRepository registrationRepository;
    private final SubjectChoiceService subjectChoiceService;
    private final PrefectAssignmentRepository prefectAssignmentRepository;
    private final StudentEvents studentEvents;
    private final StudentMapper studentMapper;
    private final AuditTrail auditTrail;

    @Transactional
    public TransferResultDTO transfer(StudentTransferRequestDTO request) {
        ValidationUtils.requireNonNull(request, "Request body");
        Branch to = support.destination(request.toBranchId(), request.studentIds());
        ValidationUtils.requireNonNull(request.toClassId(), "Destination class");
        ClassRoom classRoom = entityResolver.resolveClassRoom(request.toClassId());
        if (!Objects.equals(classRoom.getBranchId(), to.getId())) {
            throw new BadRequestException(classRoom.getName() + " does not belong to " + to.getName());
        }
        AcademicSession session = academicSessionRepository.findByIsCurrentTrue().orElse(null);

        List<Long> ids = request.studentIds().stream().distinct().toList();
        for (Long id : ids) {
            Student student = entityResolver.resolveStudent(id);
            String from = student.getUser().getBranch() == null ? "no branch" : student.getUser().getBranch().getName();
            support.move(student.getUser(), to);
            student.setCurrentClass(classRoom);
            releasePosts(student.getId());
            if (session != null) {
                enrollmentRepository.findByStudentIdAndSessionId(student.getId(), session.getId())
                        .ifPresent(enrollment -> changeClass(enrollment, classRoom));
            }
            studentEvents.broadcastUpdated(studentMapper.toResponse(student));
            auditTrail.record("STUDENT_TRANSFERRED", "Student", student.getId(),
                    student.getUser().getFullName() + " transferred from " + from + " to " + to.getName());
        }
        return new TransferResultDTO(ids.size(), List.of());
    }

    /** Prefect and class captain posts belong to the old branch. */
    private void releasePosts(Long studentId) {
        prefectAssignmentRepository.deleteByStudentId(studentId);
        classRoomRepository.findByCaptainId(studentId).forEach(room -> room.setCaptainId(null));
        classRoomRepository.findByAssistantCaptainId(studentId).forEach(room -> room.setAssistantCaptainId(null));
    }

    /** One enrollment per session, so this year's one is re-pointed and its subjects start again. */
    private void changeClass(Enrollment enrollment, ClassRoom classRoom) {
        registrationRepository.deleteAll(registrationRepository.findByEnrollmentId(enrollment.getId()));
        registrationRepository.flush();
        enrollment.setClassRoom(classRoom);
        enrollment.setSubjectChoicesSubmitted(false);
        subjectChoiceService.addCompulsoryForEnrollment(enrollment);
    }
}
