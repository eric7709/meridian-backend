package com.app.meridian.teachingAssignment.services;

import com.app.meridian.branch.BranchContext;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.academicSession.AcademicSession;
import com.app.meridian.classroom.ClassRoom;
import com.app.meridian.staff.Staff;
import com.app.meridian.subject.Subject;
import com.app.meridian.teachingAssignment.TeachingAssignment;
import com.app.meridian.teachingAssignment.TeachingAssignmentEvents;
import com.app.meridian.teachingAssignment.TeachingAssignmentRepository;
import com.app.meridian.teachingAssignment.dto.BulkTeachingAssignmentRequestDTO;
import com.app.meridian.teachingAssignment.dto.BulkTeachingAssignmentResultDTO;
import com.app.meridian.teachingAssignment.utils.TeachingAssignmentMapper;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

/**
 * Several teachers can take one subject in one class. This creates one assignment per teacher and
 * quietly skips any teacher who already has it, so re-submitting a list never fails halfway.
 */
@Service
@RequiredArgsConstructor
public class BulkCreateTeachingAssignments {

    private final EntityResolver entityResolver;
    private final TeachingAssignmentRepository teachingAssignmentRepository;
    private final TeachingAssignmentEvents teachingAssignmentEvents;
    private final TeachingAssignmentMapper teachingAssignmentMapper;

    @Transactional
    public BulkTeachingAssignmentResultDTO create(BulkTeachingAssignmentRequestDTO request) {
        ValidationUtils.requireNonNull(request, "Request body");
        if (BranchContext.current() <= 0) {
            throw new com.app.meridian.exceptions.BadRequestException("Select a branch before creating teacher assignments.");
        }
        ValidationUtils.requireNotEmpty(request.teacherIds(), "At least one teacher");
        ValidationUtils.requireNonNull(request.subjectId(), "subject");
        ValidationUtils.requireNonNull(request.classId(), "classRoom");
        ValidationUtils.requireNonNull(request.sessionId(), "session");

        Subject subject = entityResolver.resolveSubject(request.subjectId());
        ClassRoom classRoom = entityResolver.resolveClassRoom(request.classId());
        AcademicSession session = entityResolver.resolveAcademicSession(request.sessionId());

        int created = 0;
        List<String> skipped = new ArrayList<>();
        for (Long teacherId : new LinkedHashSet<>(request.teacherIds())) {
            Staff teacher = entityResolver.resolveStaff(teacherId);
            if (teachingAssignmentRepository.existsByTeacherIdAndSubjectIdAndClassRoomIdAndSessionId(
                    teacherId, subject.getId(), classRoom.getId(), session.getId())) {
                skipped.add(teacher.getUser().getFullName());
                continue;
            }
            TeachingAssignment entity = new TeachingAssignment();
            entity.setTeacher(teacher);
            entity.setSubject(subject);
            entity.setClassRoom(classRoom);
            entity.setSession(session);
            TeachingAssignment saved = teachingAssignmentRepository.save(entity);
            teachingAssignmentEvents.broadcastCreated(teachingAssignmentMapper.toResponse(saved));
            created++;
        }
        return new BulkTeachingAssignmentResultDTO(created, skipped);
    }
}
