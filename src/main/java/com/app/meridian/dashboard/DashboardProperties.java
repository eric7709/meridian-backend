package com.app.meridian.dashboard;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Dashboard-specific tuning.
 *
 * @param feeTarget the amount the "Fees Collected" card measures against — term fee income target,
 *                  in the school's currency. Optional on purpose: leave it unset and the card simply
 *                  has no percentage, because no per-term expected amount exists in the schema yet.
 *                  {@code meridian.dashboard.fee-target} in application.yml, or the
 *                  {@code DASHBOARD_FEE_TARGET} environment variable.
 */
@ConfigurationProperties(prefix = "meridian.dashboard")
public record DashboardProperties(java.math.BigDecimal feeTarget) {
}
