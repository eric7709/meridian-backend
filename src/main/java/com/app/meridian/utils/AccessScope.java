package com.app.meridian.utils;

import java.util.HashSet;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.classroom.ClassRoomRepository;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.exceptions.ForbiddenException;
import com.app.meridian.security.SecurityUtils;
import com.app.meridian.security.UserPrincipal;
import com.app.meridian.staff.Staff;
import com.app.meridian.staff.StaffRepository;
import com.app.meridian.teachingAssignment.TeachingAssignmentRepository;

import lombok.RequiredArgsConstructor;

/**
 * Row-level access: which classes and students the signed-in caller may see.
 *
 * <p>Admins and IT support see everything (the methods return {@code null}, meaning "no filter").
 * A teacher sees the classes they teach (a teaching assignment) or are form teacher of, and the
 * students enrolled in them. Anyone else (students) gets an empty scope here and uses the
 * {@code /students/me/...} endpoints instead.
 */
@Component
@RequiredArgsConstructor
public class AccessScope {

    private final StaffRepository staffRepository;
    private final TeachingAssignmentRepository teachingAssignmentRepository;
    private final ClassRoomRepository classRoomRepository;
    private final EnrollmentRepository enrollmentRepository;

    /** Class ids the caller may work with; {@code null} = all classes. */
    @Transactional(readOnly = true)
    public Set<Long> classIdsOrNull() {
        UserPrincipal me = SecurityUtils.principal();
        if (me.isAdmin()) {
            return null;
        }
        if (!me.isTeacher()) {
            return Set.of();
        }
        Long staffId = staffRepository.findByUserId(me.id()).map(Staff::getId).orElse(null);
        if (staffId == null) {
            return Set.of();
        }
        Set<Long> ids = new HashSet<>();
        teachingAssignmentRepository.findByTeacherId(staffId)
                .forEach(assignment -> ids.add(assignment.getClassRoom().getId()));
        classRoomRepository.findByFormTeacherId(staffId).forEach(room -> ids.add(room.getId()));
        return ids;
    }

    /** Student ids enrolled in those classes; {@code null} = all students. */
    @Transactional(readOnly = true)
    public Set<Long> studentIdsOrNull() {
        Set<Long> classes = classIdsOrNull();
        if (classes == null) {
            return null;
        }
        if (classes.isEmpty()) {
            return Set.of();
        }
        Set<Long> ids = new HashSet<>();
        enrollmentRepository.findByClassRoomIdIn(classes)
                .forEach(enrollment -> ids.add(enrollment.getStudent().getId()));
        return ids;
    }

    /** The caller's staff id for "only my own assignments" rules; {@code null} for admins. */
    @Transactional(readOnly = true)
    public Long teacherStaffIdOrNull() {
        UserPrincipal me = SecurityUtils.principal();
        if (me.isAdmin()) {
            return null;
        }
        return staffRepository.findByUserId(me.id()).map(Staff::getId)
                .orElseThrow(() -> new ForbiddenException("This action requires a staff profile"));
    }

    /** The caller's user id, or {@code null} for admins (who may see every user's rows). */
    public Long ownerUserIdOrNull() {
        UserPrincipal me = SecurityUtils.principal();
        return me.isAdmin() ? null : me.id();
    }

    public void requireClass(Long classId) {
        Set<Long> classes = classIdsOrNull();
        if (classes != null && (classId == null || !classes.contains(classId))) {
            throw new ForbiddenException("You can only access classes you teach");
        }
    }

    public void requireStudent(Long studentId) {
        Set<Long> students = studentIdsOrNull();
        if (students != null && (studentId == null || !students.contains(studentId))) {
            throw new ForbiddenException("You can only access students in your own classes");
        }
    }
}
