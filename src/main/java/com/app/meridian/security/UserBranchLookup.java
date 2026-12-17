package com.app.meridian.security;

import java.util.List;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * The branch an account belongs to right now. The branch inside a JWT is only a snapshot from the
 * moment of sign-in, so after a transfer an open session would keep filtering by the old branch:
 * the student could no longer be found (403 "requires a student profile") and every screen came
 * back empty until the token expired. Plain JDBC on purpose: this runs before the security context
 * exists, so no Hibernate branch filter should be involved.
 */
@Component
@RequiredArgsConstructor
public class UserBranchLookup {

    private final JdbcTemplate jdbcTemplate;

    /** The account's branch id, -1 when it has none, or {@code fallback} if it cannot be read. */
    public long current(Long userId, long fallback) {
        if (userId == null) {
            return fallback;
        }
        try {
            List<Long> rows = jdbcTemplate.query("select branch_id from users where id = ?",
                    (rs, index) -> {
                        long branch = rs.getLong(1);
                        return rs.wasNull() ? -1L : branch;
                    }, userId);
            return rows.isEmpty() ? fallback : rows.get(0);
        } catch (DataAccessException unavailable) {
            return fallback;
        }
    }
}
