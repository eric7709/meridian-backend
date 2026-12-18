package com.app.meridian.announcement.services;

import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.announcement.enums.AnnouncementAudience;
import com.app.meridian.classroom.ClassRoom;
import com.app.meridian.classroom.ClassRoomRepository;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.prefect.PrefectAssignment;
import com.app.meridian.prefect.PrefectAssignmentRepository;
import com.app.meridian.student.Student;
import com.app.meridian.student.StudentRepository;
import com.app.meridian.term.services.GetActiveTerm;

import lombok.RequiredArgsConstructor;

/**
 * Who the student-leader audiences (prefects, class captains, both) address. A class captain or
 * assistant only counts while they are still enrolled in that class this session, the same rule the
 * student dashboard uses for the captain badge.
 */
@Component
@RequiredArgsConstructor
public class StudentLeaders {

    private final StudentRepository studentRepository;
    private final PrefectAssignmentRepository prefectAssignmentRepository;
    private final ClassRoomRepository classRoomRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final GetActiveTerm getActiveTerm;

    /** The leader audiences this user belongs to. Empty for anyone who is not a student holding a post. */
    @Transactional(readOnly = true)
    public Set<AnnouncementAudience> audiencesOf(Long userId) {
        Set<AnnouncementAudience> audiences = EnumSet.noneOf(AnnouncementAudience.class);
        Student student = userId == null ? null : studentRepository.findByUserId(userId).orElse(null);
        if (student == null) {
            return audiences;
        }
        if (!prefectAssignmentRepository.findByStudentId(student.getId()).isEmpty()) {
            audiences.add(AnnouncementAudience.PREFECTS);
        }
        if (isClassLeader(student.getId())) {
            audiences.add(AnnouncementAudience.CLASS_CAPTAINS);
        }
        if (!audiences.isEmpty()) {
            audiences.add(AnnouncementAudience.STUDENT_LEADERS);
        }
        return audiences;
    }

    /** User ids of every student the audience addresses, within one branch (null = every branch). */
    @Transactional(readOnly = true)
    public Set<Long> userIds(AnnouncementAudience audience, Long branchId) {
        Set<Long> studentIds = new LinkedHashSet<>();
        if (audience == AnnouncementAudience.PREFECTS || audience == AnnouncementAudience.STUDENT_LEADERS) {
            prefectAssignmentRepository.findAll().stream()
                    .filter(a -> branchId == null || branchId.equals(a.getBranchId()))
                    .map(PrefectAssignment::getStudentId)
                    .forEach(studentIds::add);
        }
        if (audience == AnnouncementAudience.CLASS_CAPTAINS || audience == AnnouncementAudience.STUDENT_LEADERS) {
            studentIds.addAll(currentCaptainStudentIds(branchId));
        }
        if (studentIds.isEmpty()) {
            return Set.of();
        }
        return studentRepository.findAllById(studentIds).stream()
                .map(Student::getUser)
                .filter(Objects::nonNull)
                .map(user -> user.getId())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private boolean isClassLeader(Long studentId) {
        Long sessionId = currentSessionId();
        if (sessionId == null) {
            return false;
        }
        return enrollmentRepository.findByStudentIdAndSessionId(studentId, sessionId)
                .map(enrollment -> {
                    ClassRoom room = enrollment.getClassRoom();
                    return Objects.equals(room.getCaptainId(), studentId)
                            || Objects.equals(room.getAssistantCaptainId(), studentId);
                })
                .orElse(false);
    }

    private Set<Long> currentCaptainStudentIds(Long branchId) {
        Set<Long> ids = new LinkedHashSet<>();
        Long sessionId = currentSessionId();
        if (sessionId == null) {
            return ids;
        }
        for (ClassRoom room : classRoomRepository.findAll()) {
            if ((branchId != null && !branchId.equals(room.getBranchId()))
                    || (room.getCaptainId() == null && room.getAssistantCaptainId() == null)) {
                continue;
            }
            Set<Long> roster = enrollmentRepository.findByClassRoomIdAndSessionId(room.getId(), sessionId).stream()
                    .map(enrollment -> enrollment.getStudent().getId())
                    .collect(Collectors.toSet());
            if (room.getCaptainId() != null && roster.contains(room.getCaptainId())) {
                ids.add(room.getCaptainId());
            }
            if (room.getAssistantCaptainId() != null && roster.contains(room.getAssistantCaptainId())) {
                ids.add(room.getAssistantCaptainId());
            }
        }
        return ids;
    }

    private Long currentSessionId() {
        try {
            return getActiveTerm.get().getSession().getId();
        } catch (BadRequestException noActiveTerm) {
            return null;
        }
    }
}
