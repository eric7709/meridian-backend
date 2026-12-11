package com.app.meridian.dashboard.dto;

/**
 * One bar-pair of the "Enrollment Trends" chart: a session's enrolments split by gender.
 *
 * @param year  the session's starting year, taken from its label ("2026/2027" → 2026)
 * @param boys  male students enrolled in that session
 * @param girls female students enrolled in that session
 * @param total boys + girls, so the chart can label a point without adding it up itself
 */
public record EnrollmentTrendDTO(int year, long boys, long girls, long total) {
}
