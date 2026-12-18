package com.app.meridian.teachingAssignment.services;

import java.util.Iterator;
import com.app.meridian.exceptions.ConflictException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.resultSheet.ResultSheetRepository;
import com.app.meridian.teachingAssignment.TeachingAssignment;
import com.app.meridian.teachingAssignment.TeachingAssignmentEvents;
import com.app.meridian.teachingAssignment.TeachingAssignmentRepository;
import com.app.meridian.timetableSlot.TimetableSlot;
import com.app.meridian.timetableSlot.TimetableSlotRepository;
import com.app.meridian.utils.ValidationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deletes an assignment without relying on database ON DELETE CASCADE rules, which
 * ddl-auto=update never adds to foreign keys that already exist. Timetable links are
 * cleaned up here; graded work (result sheets and their scores) is never deleted silently.
 */
@Service
@RequiredArgsConstructor
public class DeleteTeachingAssignment {

    private final TeachingAssignmentRepository teachingAssignmentRepository;
    private final TeachingAssignmentEvents teachingAssignmentEvents;
    private final TimetableSlotRepository timetableSlotRepository;
    private final ResultSheetRepository resultSheetRepository;

    @Transactional
    public void delete(Long id) {
        ValidationUtils.requireNonNull(id, "TeachingAssignment ID");
        TeachingAssignment assignment = teachingAssignmentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("TeachingAssignment not found"));

        if (resultSheetRepository.existsByAssignmentId(id)) {
            throw new ConflictException(
                    "This assignment already has result sheets with scores, so it can't be deleted.");
        }

        clearTimetable(id);

        teachingAssignmentRepository.delete(assignment);
        teachingAssignmentEvents.broadcastDeleted(id);
    }

    /**
     * Takes an assignment off the timetable without deleting it: slots where it is the only teacher
     * are removed, and where a co-teacher exists they take the lesson over. Used on its own when a
     * teacher is transferred but the assignment has to stay because result sheets point at it.
     */
    @Transactional
    public void clearTimetable(Long id) {
        ValidationUtils.requireNonNull(id, "TeachingAssignment ID");
        for (TimetableSlot slot : timetableSlotRepository.findAllUsingAssignment(id)) {
            slot.getAdditionalAssignments().removeIf(a -> id.equals(a.getId()));
            if (id.equals(slot.getAssignment().getId())) {
                Iterator<TeachingAssignment> coTeachers = slot.getAdditionalAssignments().iterator();
                if (coTeachers.hasNext()) {
                    // A co-teacher takes over the lesson, so the slot survives.
                    slot.setAssignment(coTeachers.next());
                    coTeachers.remove();
                    timetableSlotRepository.save(slot);
                } else {
                    timetableSlotRepository.delete(slot);
                }
            } else {
                timetableSlotRepository.save(slot);
            }
        }
        timetableSlotRepository.flush();
    }
}
