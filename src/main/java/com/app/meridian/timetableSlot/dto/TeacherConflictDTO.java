package com.app.meridian.timetableSlot.dto;

import java.time.LocalTime;

/** A lesson the same teacher already has at an overlapping time, in some other class. */
public record TeacherConflictDTO(Long slotId, String teacherName, String className, String subjectName,
        String dayOfWeek, LocalTime startTime, LocalTime endTime) {
}
