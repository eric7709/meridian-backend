package com.app.meridian.timetableSlot.dto;

import java.util.List;

/**
 * Availability of a proposed timetable slot.
 *
 * @param available        false only for a hard clash: the class or the room is already taken then
 * @param reason           why, when {@code available} is false
 * @param teacherConflicts lessons the teacher already has at that time. This does not block: the admin
 *                         is asked, and confirming removes those lessons and creates the new one
 */
public record SlotAvailabilityResponseDTO(boolean available, String reason, List<TeacherConflictDTO> teacherConflicts) {

    public SlotAvailabilityResponseDTO(boolean available, String reason) {
        this(available, reason, List.of());
    }
}
