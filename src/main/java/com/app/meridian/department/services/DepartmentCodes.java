package com.app.meridian.department.services;

import com.app.meridian.exceptions.BadRequestException;

/** The department code is exactly three digits, because it sits in the middle of an admission number. */
final class DepartmentCodes {

    private DepartmentCodes() {
    }

    /** Blank means "no code"; anything else must be three digits. */
    static String normalise(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String code = raw.trim();
        if (!code.matches("\\d{3}")) {
            throw new BadRequestException("Department code must be exactly 3 digits, e.g. 514");
        }
        if ("000".equals(code)) {
            throw new BadRequestException("Department code 000 is reserved for students with no department");
        }
        return code;
    }
}
