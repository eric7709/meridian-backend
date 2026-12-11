package com.app.meridian.dashboard;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import org.springframework.web.bind.annotation.RequestParam;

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

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN','IT_SUPPORT','TEACHER')")
    public DashboardStatsDTO stats() {
        return getDashboardStats.stats();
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
