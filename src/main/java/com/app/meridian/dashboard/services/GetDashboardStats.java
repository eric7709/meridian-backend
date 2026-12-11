package com.app.meridian.dashboard.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.academicSession.AcademicSession;
import com.app.meridian.academicSession.AcademicSessionRepository;
import com.app.meridian.classroom.ClassRoomRepository;
import com.app.meridian.dashboard.DashboardProperties;
import com.app.meridian.dashboard.dto.DashboardStatsDTO;
import com.app.meridian.dashboard.dto.DashboardStatsDTO.ClassesCard;
import com.app.meridian.dashboard.dto.DashboardStatsDTO.FeesCard;
import com.app.meridian.dashboard.dto.DashboardStatsDTO.StaffCard;
import com.app.meridian.dashboard.dto.DashboardStatsDTO.StudentsCard;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.feePayment.dto.FeeSummaryDTO;
import com.app.meridian.feePayment.services.GetFeeSummary;
import com.app.meridian.leaveRequest.services.GetStaffOnLeave;
import com.app.meridian.schoolSettings.SchoolSettings;
import com.app.meridian.schoolSettings.services.GetSchoolSettings;
import com.app.meridian.staff.StaffRepository;
import com.app.meridian.student.StudentRepository;

import lombok.RequiredArgsConstructor;

/**
 * Assembles the dashboard cards in one request instead of the four the frontend used to make.
 *
 * <p>
 * It composes the existing services — {@link GetFeeSummary}, {@link GetStaffOnLeave},
 * {@link GetSchoolSettings} — rather than querying the same tables a second way, so a card here and
 * the detail screen it links to can never disagree.
 */
@Service
@RequiredArgsConstructor
public class GetDashboardStats {

    private final StudentRepository studentRepository;
    private final StaffRepository staffRepository;
    private final ClassRoomRepository classRoomRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AcademicSessionRepository sessionRepository;
    private final GetStaffOnLeave getStaffOnLeave;
    private final GetSchoolSettings getSchoolSettings;
    private final GetFeeSummary getFeeSummary;
    private final DashboardProperties properties;

    @Transactional(readOnly = true)
    public DashboardStatsDTO stats() {
        SchoolSettings settings = getSchoolSettings.get();
        Long termId = settings.getCurrentTerm() == null ? null : settings.getCurrentTerm().getId();
        Long sessionId = currentSessionId(settings);

        return new DashboardStatsDTO(
                studentsCard(sessionId),
                new StaffCard(staffRepository.count(), getStaffOnLeave.countToday()),
                feesCard(settings, termId),
                classesCard());
    }

    private StudentsCard studentsCard(Long sessionId) {
        long total = studentRepository.count();
        // "new this term": enrolled in the current session. Enrolments, not student rows, so a
        // re-enrolled student is not counted twice for the same session. Counted by the database —
        // loading 1,248 enrolment rows to ask how many there are is how an aggregator gets a bad name.
        long newInCurrentSession = sessionId == null ? 0 : enrollmentRepository.countBySessionId(sessionId);
        return new StudentsCard(total, newInCurrentSession);
    }

    private FeesCard feesCard(SchoolSettings settings, Long termId) {
        java.math.BigDecimal target = properties.feeTarget();
        if (!Boolean.TRUE.equals(settings.getFeesEnabled())) {
            // module switched off: report it, do not throw — one hidden card must not blank the page
            return new FeesCard(false, java.math.BigDecimal.ZERO, 0L, 0L, target, null);
        }
        FeeSummaryDTO summary = getFeeSummary.summary(termId);
        Double percent = target == null || target.signum() <= 0
                ? null
                : summary.collected().multiply(java.math.BigDecimal.valueOf(100))
                        .divide(target, 1, java.math.RoundingMode.HALF_UP).doubleValue();
        return new FeesCard(true, summary.collected(), summary.payments(), summary.studentsPaid(), target, percent);
    }

    private ClassesCard classesCard() {
        // A class no longer belongs to a session (enrolments carry the session), so this is every class.
        // Two counts, no entities loaded.
        return new ClassesCard(classRoomRepository.count(), classRoomRepository.countByFormTeacherIsNull());
    }

    private Long currentSessionId(SchoolSettings settings) {
        if (settings.getCurrentTerm() != null && settings.getCurrentTerm().getSession() != null) {
            return settings.getCurrentTerm().getSession().getId();
        }
        return sessionRepository.findByIsCurrentTrue().map(AcademicSession::getId).orElse(null);
    }
}
