package com.app.meridian.dashboard.services;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.academicSession.AcademicSession;
import com.app.meridian.academicSession.AcademicSessionRepository;
import com.app.meridian.dashboard.dto.EnrollmentTrendDTO;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.student.enums.Gender;

import lombok.RequiredArgsConstructor;

/**
 * "Enrollment Trends": how many students were enrolled in each of the last N sessions, split by
 * gender. One grouped query, no entities loaded, no N+1 across sessions.
 *
 * <p>
 * The year for a session comes from its label ("2026/2027" → 2026) rather than from a date function,
 * because H2 and Postgres disagree about {@code year()} in JPQL and the label is what the school
 * actually calls the year.
 */
@Service
@RequiredArgsConstructor
public class GetEnrollmentTrends {

    private static final int MIN_YEARS = 1;
    private static final int MAX_YEARS = 20;

    private final AcademicSessionRepository sessionRepository;
    private final EnrollmentRepository enrollmentRepository;

    @Transactional(readOnly = true)
    public List<EnrollmentTrendDTO> trends(int years) {
        int span = Math.min(Math.max(years, MIN_YEARS), MAX_YEARS);

        List<AcademicSession> sessions = sessionRepository.findAll().stream()
                .sorted(Comparator.comparingInt(GetEnrollmentTrends::yearOf))
                .toList();
        if (sessions.isEmpty()) {
            return List.of();
        }
        int lastYear = yearOf(sessions.get(sessions.size() - 1));
        int firstYear = lastYear - span + 1;
        List<AcademicSession> window = sessions.stream()
                .filter(session -> yearOf(session) >= firstYear)
                .toList();
        if (window.isEmpty()) {
            return List.of();
        }

        // tally per session: [0] = boys, [1] = girls
        Map<Long, long[]> tally = new HashMap<>();
        List<Long> ids = window.stream().map(AcademicSession::getId).toList();
        for (Object[] row : enrollmentRepository.countBySessionAndGender(ids)) {
            Long sessionId = (Long) row[0];
            Gender gender = (Gender) row[1];
            long count = ((Number) row[2]).longValue();
            long[] counts = tally.computeIfAbsent(sessionId, key -> new long[2]);
            if (gender == Gender.FEMALE) {
                counts[1] += count;
            } else {
                counts[0] += count;
            }
        }

        return window.stream()
                .map(session -> {
                    long[] counts = tally.getOrDefault(session.getId(), new long[2]);
                    return new EnrollmentTrendDTO(yearOf(session), counts[0], counts[1], counts[0] + counts[1]);
                })
                .toList();
    }

    private static int yearOf(AcademicSession session) {
        String label = session.getLabel();
        if (label != null && label.length() >= 4) {
            try {
                return Integer.parseInt(label.substring(0, 4));
            } catch (NumberFormatException ignored) {
                // fall through to the start date
            }
        }
        return session.getStartDate() == null ? 0 : session.getStartDate().getYear();
    }
}
