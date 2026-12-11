package com.app.meridian.department.enums;

/**
 * ACADEMIC: a department students can belong to (it has a code used in admission numbers).
 * STAFF_ONLY: a unit that only groups staff, e.g. Junior Secondary, IT, Senate, School Owner.
 * Existing departments with no type are treated as ACADEMIC.
 */
public enum DepartmentType {
    ACADEMIC, STAFF_ONLY;
}
