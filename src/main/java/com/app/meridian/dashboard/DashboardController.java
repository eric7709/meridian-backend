package com.app.meridian.dashboard;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.RequestParam;

import com.app.meridian.dashboard.dto.DashboardFilter;
import com.app.meridian.dashboard.dto.DashboardStatsDTO;
import com.app.meridian.dashboard.dto.EnrollmentTrendDTO;
import com.app.meridian.dashboard.services.GetDashboardStats;
import com.app.meridian.dashboard.services.GetEnrollmentTrends;

import lombok.RequiredArgsConstructor;

/**
 * The four headline cards, in one call: {@code GET /api/meridian/dashboard/stats}.
 *
 * <p>
 * Teachers get it too — their dashboard shows the same school-wide totals.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/meridian/dashboard")
public class DashboardController {

    private final GetDashboardStats getDashboardStats;
    private final GetEnrollmentTrends getEnrollmentTrends;

    /**
     * <pre>GET /api/meridian/dashboard/stats?sessionId=3&amp;termId=all&amp;from=2026-01-01&amp;to=2026-03-31</pre>
     *
     * <p>
     * {@code sessionId} / {@code termId} take an id or {@code all}; {@code from} / {@code to} are
     * ISO dates. Send none of them and the cards show the current term.
     */
    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN','IT_SUPPORT','TEACHER')")
    public DashboardStatsDTO stats(
            @RequestParam(required = false) String sessionId,
            @RequestParam(required = false) String termId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return getDashboardStats.stats(new DashboardFilter(sessionId, termId, from, to));
    }

    /**
     * The "Enrollment Trends" chart: one point per session, split by gender.
     *
     * <pre>GET /api/meridian/dashboard/enrollment-trends?years=6</pre>
     */
    @GetMapping("/enrollment-trends")
    @PreAuthorize("hasAnyRole('ADMIN','IT_SUPPORT','TEACHER')")
    public List<EnrollmentTrendDTO> enrollmentTrends(@RequestParam(defaultValue = "6") int years) {
        return getEnrollmentTrends.trends(years);
    }
}
