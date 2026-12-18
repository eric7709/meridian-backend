package com.app.meridian.termReport.services;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.enrollment.Enrollment;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.term.Term;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.student.Student;
import com.app.meridian.resultSheet.ResultSheet;
import com.app.meridian.resultSheet.ResultSheetRepository;
import com.app.meridian.score.Score;
import com.app.meridian.score.ScoreRepository;
import com.app.meridian.termReport.TermReport;
import com.app.meridian.cache.CacheNames;
import com.app.meridian.termReport.TermReportRepository;
import com.app.meridian.resultSheet.enums.ResultSheetStatus;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

/**
 * Averages and class positions are recomputed from approved sheets only, every time a sheet is
 * approved (so only an admin approving a sheet triggers it; teachers never compute). Each subject
 * counts once per student even when two teachers share it. Ties share a position.
 */
@Service
@RequiredArgsConstructor
public class ComputeTermReports {

    private final ResultSheetRepository resultSheetRepository;
    private final ScoreRepository scoreRepository;
    private final TermReportRepository termReportRepository;
    private final EnrollmentRepository enrollmentRepository;

    @Transactional
    @CacheEvict(cacheNames = CacheNames.TERM_REPORTS_BY_STUDENT, allEntries = true)
    public int compute(Term term, Long classId) {
        ValidationUtils.requireNonNull(term, "Term");
        ValidationUtils.requireNonNull(classId, "Class");
        List<Enrollment> roster = enrollmentRepository.findByClassRoomIdAndSessionId(classId,
                term.getSession().getId());
        if (roster.isEmpty()) {
            throw new BadRequestException("This class has no students enrolled for the session");
        }
        // Latest approval last, so when two teachers both scored the same student in a subject the
        // most recently approved score is the one that counts.
        List<ResultSheet> approved = new ArrayList<>(resultSheetRepository
                .findByAssignmentClassRoomIdAndTermIdAndStatus(classId, term.getId(), ResultSheetStatus.APPROVED));
        approved.sort(Comparator.comparing(ResultSheet::getReviewedAt,
                Comparator.nullsFirst(Comparator.<java.time.LocalDateTime>naturalOrder())));
        Map<Long, List<Score>> scoresBySheet = new HashMap<>();
        if (!approved.isEmpty()) {
            for (Score score : scoreRepository.findBySheetIdIn(approved.stream().map(ResultSheet::getId).toList())) {
                scoresBySheet.computeIfAbsent(score.getSheet().getId(), key -> new ArrayList<>()).add(score);
            }
        }
        Map<Long, Student> students = new HashMap<>();
        for (Enrollment enrollment : roster) {
            students.put(enrollment.getStudent().getId(), enrollment.getStudent());
        }
        // student -> subject -> total. A subject taught by two teachers has two sheets, but it still
        // counts once per student; splitting a class between them works too (each student is scored once).
        Map<Long, Map<Long, Double>> totalsBySubject = new HashMap<>();
        for (ResultSheet sheet : approved) {
            Long subjectId = sheet.getAssignment().getSubject().getId();
            for (Score score : scoresBySheet.getOrDefault(sheet.getId(), List.of())) {
                Long studentId = score.getStudent().getId();
                if (score.getTotal() == null || !students.containsKey(studentId)) {
                    continue;
                }
                totalsBySubject.computeIfAbsent(studentId, key -> new HashMap<>()).put(subjectId, score.getTotal());
            }
        }
        Map<Long, Double> averages = new HashMap<>();
        totalsBySubject.forEach((studentId, perSubject) -> averages.put(studentId,
                round(perSubject.values().stream().mapToDouble(Double::doubleValue).sum() / perSubject.size())));
        List<Map.Entry<Long, Double>> ranked = new ArrayList<>(averages.entrySet());
        ranked.sort(Map.Entry.<Long, Double>comparingByValue(Comparator.reverseOrder()));
        Map<Long, Integer> positions = new HashMap<>();
        int lastPosition = 0;
        Double previous = null;
        for (int i = 0; i < ranked.size(); i++) {
            Map.Entry<Long, Double> entry = ranked.get(i);
            if (previous == null || Double.compare(previous, entry.getValue()) != 0) {
                lastPosition = i + 1;
                previous = entry.getValue();
            }
            positions.put(entry.getKey(), lastPosition);
        }
        for (Map.Entry<Long, Double> entry : ranked) {
            Long studentId = entry.getKey();
            TermReport report = termReportRepository
                    .findByStudentIdAndTermId(studentId, term.getId())
                    .orElseGet(() -> {
                        TermReport created = new TermReport();
                        created.setStudent(students.get(studentId));
                        created.setTerm(term);
                        return created;
                    });
            report.setAverage(entry.getValue());
            report.setClassPosition(positions.get(studentId));
            report.setClassSize(roster.size());
            termReportRepository.save(report);
        }
        return ranked.size();
    }

    private Double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
