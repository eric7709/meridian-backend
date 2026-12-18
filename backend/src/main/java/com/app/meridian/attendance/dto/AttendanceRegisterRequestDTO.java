package com.app.meridian.attendance.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * The class register for one day.
 *
 * <p>Only {@code classId} and {@code entries} are needed for the normal case:
 *
 * <pre>{"classId":2,"entries":[{"studentId":5,"status":"PRESENT"}]}</pre>
 *
 * <ul>
 *   <li>{@code termId} — leave it out and the server uses the <em>active</em> term. Send it only to
 *       correct a register that belongs to another term.</li>
 *   <li>{@code date} — leave it out for today, in the school's timezone
 *       ({@code meridian.timezone}, default Africa/Lagos). Send it to back-fill an earlier day in
 *       the same session; a date outside the term's session is rejected with 400.</li>
 * </ul>
 *
 * <p>The response echoes the term and date that were actually used, so the client never has to
 * guess what "today" meant.
 */
public record AttendanceRegisterRequestDTO(Long termId, Long classId, LocalDate date,
        List<AttendanceEntryDTO> entries) {
}
