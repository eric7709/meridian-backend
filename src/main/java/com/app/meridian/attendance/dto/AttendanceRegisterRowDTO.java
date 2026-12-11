package com.app.meridian.attendance.dto;

import com.app.meridian.attendance.enums.AttendanceStatus;

/**
 * One row of the register screen: the student, and the status already recorded for that day — null
 * when the day has not been marked yet.
 */
public record AttendanceRegisterRowDTO(Long studentId, String studentNo, String studentName,
        AttendanceStatus status) {
}
