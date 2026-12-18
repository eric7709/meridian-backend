package com.app.meridian.transfer.services;

import java.util.ArrayList;
import java.util.List;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.academicSession.AcademicSession;
import com.app.meridian.academicSession.AcademicSessionRepository;
import com.app.meridian.auditLog.services.AuditTrail;
import com.app.meridian.branch.Branch;
import com.app.meridian.cache.CacheNames;
import com.app.meridian.classroom.ClassRoomRepository;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.resultSheet.ResultSheetRepository;
import com.app.meridian.staff.Staff;
import com.app.meridian.staff.StaffEvents;
import com.app.meridian.staff.utils.StaffMapper;
import com.app.meridian.teachingAssignment.TeachingAssignment;
import com.app.meridian.teachingAssignment.TeachingAssignmentRepository;
import com.app.meridian.teachingAssignment.services.DeleteTeachingAssignment;
import com.app.meridian.transfer.dto.StaffTransferRequestDTO;
import com.app.meridian.transfer.dto.TransferResultDTO;
import com.app.meridian.user.enums.Role;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

/** Moves staff and frees the duties they held in the old branch. The staff number is kept. All or nothing. */
@Service
@RequiredArgsConstructor
public class TransferStaff {

    private final TransferSupport support;
    private final EntityResolver entityResolver;
    private final ClassRoomRepository classRoomRepository;
    private final AcademicSessionRepository academicSessionRepository;
    private final TeachingAssignmentRepository teachingAssignmentRepository;
    private final DeleteTeachingAssignment deleteTeachingAssignment;
    private final ResultSheetRepository resultSheetRepository;
    private final StaffEvents staffEvents;
    private final StaffMapper staffMapper;
    private final AuditTrail auditTrail;

    @Transactional
    @CacheEvict(cacheNames = CacheNames.CLASS_TIMETABLE, allEntries = true)
    public TransferResultDTO transfer(StaffTransferRequestDTO request) {
        ValidationUtils.requireNonNull(request, "Request body");
        Branch to = support.destination(request.toBranchId(), request.staffIds());
        AcademicSession session = academicSessionRepository.findByIsCurrentTrue().orElse(null);
        List<String> notes = new ArrayList<>();

        List<Long> ids = request.staffIds().stream().distinct().toList();
        for (Long id : ids) {
            Staff staff = entityResolver.resolveStaff(id);
            Role role = staff.getUser().getRole();
            if (role == Role.PRINCIPAL || role == Role.SUPERADMIN) {
                throw new BadRequestException(staff.getUser().getFullName()
                        + " is not tied to a single branch and can't be transferred");
            }
            String from = staff.getUser().getBranch() == null ? "no branch" : staff.getUser().getBranch().getName();
            support.move(staff.getUser(), to);
            classRoomRepository.findByFormTeacherId(staff.getId()).forEach(room -> room.setFormTeacher(null));
            if (session != null) {
                release(staff, session, notes);
            }
            staffEvents.broadcastUpdated(staffMapper.toResponse(staff));
            auditTrail.record("STAFF_TRANSFERRED", "Staff", staff.getId(),
                    staff.getUser().getFullName() + " transferred from " + from + " to " + to.getName());
        }
        return new TransferResultDTO(ids.size(), notes);
    }

    private void release(Staff staff, AcademicSession session, List<String> notes) {
        int kept = 0;
        for (TeachingAssignment assignment : teachingAssignmentRepository
                .findByTeacherIdAndSessionId(staff.getId(), session.getId())) {
            // Result sheets point at the assignment, so those can't be removed.
            if (resultSheetRepository.existsByAssignmentId(assignment.getId())) {
                kept++;
            } else {
                deleteTeachingAssignment.delete(assignment.getId());
            }
        }
        if (kept > 0) {
            notes.add(staff.getUser().getFullName() + " still has " + kept
                    + " teaching assignment(s) with result sheets in the old branch. Reassign them there.");
        }
    }
}
