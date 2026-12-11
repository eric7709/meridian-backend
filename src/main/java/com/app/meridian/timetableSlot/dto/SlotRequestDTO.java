package com.app.meridian.timetableSlot.dto;

import java.time.LocalTime;
import com.app.meridian.timetableSlot.enums.DayOfWeek;

/**
 * Create / update payload for a timetable slot.
 *
 * @param replaceConflict true when the admin has confirmed that the teacher's other lesson at the same
 *                        time should be removed to make room for this one
 */
public record SlotRequestDTO(Long assignmentId, Long termId, DayOfWeek dayOfWeek,
        LocalTime startTime, LocalTime endTime, String room, Boolean replaceConflict) {

    public SlotRequestDTO(Long assignmentId, Long termId, DayOfWeek dayOfWeek,
            LocalTime startTime, LocalTime endTime, String room) {
        this(assignmentId, termId, dayOfWeek, startTime, endTime, room, null);
    }
}
