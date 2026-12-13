package com.app.meridian.dashboard.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.academicSession.AcademicSession;
import com.app.meridian.academicSession.AcademicSessionRepository;
import com.app.meridian.classroom.ClassRoomRepository;
import com.app.meridian.dashboard.DashboardProperties;
import com.app.meridian.dashboard.dto.DashboardFilter;
import com.app.meridian.dashboard.dto.DashboardStatsDTO;
import com.app.meridian.dashboard.dto.DashboardStatsDTO.ClassesCard;
import com.app.meridian.dashboard.dto.DashboardStatsDTO.FeesCard;
import com.app.meridian.dashboard.dto.DashboardStatsDTO.Scope;
import com.app.meridian.dashboard.dto.DashboardStatsDTO.StaffCard;
import com.app.meridian.dashboard.dto.DashboardStatsDTO.StudentsCard;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.feePayment.dto.FeePaymentSearchCriteria;
import com.app.meridian.feePayment.dto.FeeSummaryDTO;
import com.app.meridian.feePayment.services.GetFeeSummary;
import com.app.meridian.leaveRequest.services.GetStaffOnLeave;
import com.app.meridian.schoolSettings.SchoolSettings;
import com.app.meridian.schoolSettings.services.GetSchoolSettings;
import com.app.meridian.staff.StaffRepository;
import com.app.meridian.student.StudentRepository;
import com.app.meridian.term.Term;
import com.app.meridian.term.TermRepository;

import lombok.RequiredArgsConstructor;

/**
 * Assembles the dashboard cards in one request, for whatever session / term / date range the admin
 * picked.
 *
 * <p>
 * It composes the existing services — {@link GetFeeSummary}, {@link GetStaffOnLeave},
 * {@link GetSchoolSettings} — rather than querying the same tables a second way, so a card here and
 * the detail screen it links to can never disagree.
 *
 * <p>
 * What each card follows:
 * <ul>
 * <li><b>Students</b> — total is the whole school; the second number is students enrolled inside the
 * session and enrolment dates.</li>
 * <li><b>Staff</b> — total is the whole school; on-leave follows the date range (today when none).</li>
 * <li><b>Fees</b> — follows term, session and payment dates.</li>
 * <li><b>Classes</b> — every class when nothing is chosen, otherwise the classes that have enrolments
 * inside the session and dates.</li>
 * </ul>
 * A term belongs to one session and enrolments are per session, so choosing a term also narrows the
 * session.
 */
@Service
@RequiredArgsConstructor
public class GetDashboardStats {

    private final StudentRepository studentRepository;
    private final StaffRepository staffRepository;
    private final ClassRoomRepository classRoomRepository;
    private final AcademicSessionRepository sessionRepository;
    private final TermRepository termRepository;
    private final EnrollmentScopeQueries enrollmentQueries;
    private final GetStaffOnLeave getStaffOnLeave;
    private final GetSchoolSettings getSchoolSettings;
    private final GetFeeSummary getFeeSummary;
    private final DashboardProperties properties;

    /** No filter chosen: the current term, as before. */
    @Transactional(readOnly = true)
    public DashboardStatsDTO stats() {
        return stats(DashboardFilter.none());
    }

    @Transactional(readOnly = true)
    public DashboardStatsDTO stats(DashboardFilter filter) {
        SchoolSettings settings = getSchoolSettings.get();
        Scope scope = resolve(filter, settings);
        boolean scoped = scope.sessionId() != null || scope.from() != null || scope.to() != null;

        return new DashboardStatsDTO(
                studentsCard(scope),
                new StaffCard(staffRepository.count(), getStaffOnLeave.countBetween(scope.from(), scope.to())),
                feesCard(settings, scope),
                classesCard(scope, scoped),
                scope);
    }

    // ---- filter -> scope ----------------------------------------------------------------------

    private Scope resolve(DashboardFilter filter, SchoolSettings settings) {
        if (filter.from() != null && filter.to() != null && filter.from().isAfter(filter.to())) {
            throw new BadRequestException("The start date must be on or before the end date");
        }
        if (filter.isEmpty()) {
            Long termId = settings.getCurrentTerm() == null ? null : settings.getCurrentTerm().getId();
            return new Scope(currentSessionId(settings), termId, null, null);
        }

        Long sessionId = parseId(filter.session(), "session");
        Long termId = parseId(filter.term(), "term");

        if (sessionId != null && !sessionRepository.existsById(sessionId)) {
            throw new NotFoundException("Session not found");
        }
        if (termId != null) {
            Term term = termRepository.findById(termId).orElseThrow(() -> new NotFoundException("Term not found"));
            Long termSessionId = term.getSession() == null ? null : term.getSession().getId();
            if (sessionId != null && termSessionId != null && !sessionId.equals(termSessionId)) {
                throw new BadRequestException("That term does not belong to the selected session");
            }
            if (sessionId == null) {
                sessionId = termSessionId;
            }
        }
        return new Scope(sessionId, termId, filter.from(), filter.to());
    }

    /** {@code null}/blank/{@code all} → null (everything); a number → that id; anything else → 400. */
    private static Long parseId(String value, String name) {
        if (value == null || value.isBlank() || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException e) {
            throw new BadRequestException("Invalid " + name + ": use an id or 'all'");
        }
    }

    // ---- cards --------------------------------------------------------------------------------

    private StudentsCard studentsCard(Scope scope) {
        long total = studentRepository.count();
        // Distinct students enrolled inside the scope, counted by the database. With no filter the
        // scope is "ever enrolled"; with the default (current session) it is the old "+N this term".
        long enrolled = enrollmentQueries.students(scope.sessionId(), scope.from(), scope.to());
        return new StudentsCard(total, enrolled);
    }

    private FeesCard feesCard(SchoolSettings settings, Scope scope) {
        BigDecimal target = properties.feeTarget();
        if (!Boolean.TRUE.equals(settings.getFeesEnabled())) {
            // module switched off: report it, do not throw — one hidden card must not blank the page
            return new FeesCard(false, BigDecimal.ZERO, 0L, 0L, target, null);
        }
        FeePaymentSearchCriteria criteria = new FeePaymentSearchCriteria();
        criteria.setTermId(scope.termId());
        criteria.setSessionId(scope.sessionId());
        criteria.setMinPaidOn(scope.from());
        criteria.setMaxPaidOn(scope.to());
        FeeSummaryDTO summary = getFeeSummary.summary(criteria);

        // A percentage only means something against one whole term: not with several terms or a
        // partial date window.
        boolean wholeTerm = scope.termId() != null && scope.from() == null && scope.to() == null;
        Double percent = !wholeTerm || target == null || target.signum() <= 0
                ? null
                : summary.collected().multiply(BigDecimal.valueOf(100))
                        .divide(target, 1, RoundingMode.HALF_UP).doubleValue();
        return new FeesCard(true, summary.collected(), summary.payments(), summary.studentsPaid(), target, percent);
    }

    private ClassesCard classesCard(Scope scope, boolean scoped) {
        if (!scoped) {
            // Nothing narrows it: every class. Two counts, no entities loaded.
            return new ClassesCard(classRoomRepository.count(), classRoomRepository.countByFormTeacherIsNull());
        }
        LocalDate from = scope.from();
        LocalDate to = scope.to();
        return new ClassesCard(
                enrollmentQueries.classes(scope.sessionId(), from, to),
                enrollmentQueries.classesWithoutFormTeacher(scope.sessionId(), from, to));
    }

    private Long currentSessionId(SchoolSettings settings) {
        if (settings.getCurrentTerm() != null && settings.getCurrentTerm().getSession() != null) {
            return settings.getCurrentTerm().getSession().getId();
        }
        return sessionRepository.findByIsCurrentTrue().map(AcademicSession::getId).orElse(null);
    }
}
