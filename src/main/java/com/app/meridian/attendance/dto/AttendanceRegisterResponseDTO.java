package com.app.meridian.attendance.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * What the mark screen loads: the whole roster for the detected term and day, with the marks that
 * are already recorded. Nothing here has to be worked out by the client.
 *
 * @param termId       the term that was detected (active) or explicitly requested
 * @param termName     FIRST / SECOND / THIRD
 * @param sessionLabel e.g. 2026/2027
 * @param date         today in the school's timezone, or the date that was requested
 * @param marked       how many rows already carry a status
 */
public record AttendanceRegisterResponseDTO(Long termId, String termName, String sessionLabel,
        LocalDate date, int marked, List<AttendanceRegisterRowDTO> entries) {
}
