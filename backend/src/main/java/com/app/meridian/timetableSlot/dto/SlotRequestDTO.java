package com.app.meridian.timetableSlot.dto;

import java.time.LocalTime;
import java.util.List;
import com.app.meridian.timetableSlot.enums.DayOfWeek;

/** Create/update payload. assignmentIds supports co-teachers; assignmentId remains for old clients. */
public record SlotRequestDTO(Long assignmentId, Long termId, DayOfWeek dayOfWeek,
        LocalTime startTime, LocalTime endTime, String room, Boolean replaceConflict, List<Long> assignmentIds) {
    public SlotRequestDTO(Long assignmentId, Long termId, DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime, String room) {
        this(assignmentId, termId, dayOfWeek, startTime, endTime, room, null, null);
    }
    public SlotRequestDTO(Long assignmentId, Long termId, DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime, String room, Boolean replaceConflict) {
        this(assignmentId, termId, dayOfWeek, startTime, endTime, room, replaceConflict, null);
    }
}
