package com.app.meridian.department.dto;

import com.app.meridian.department.enums.DepartmentType;

/**
 * @param code 3 digits, only for ACADEMIC departments (it is part of admission numbers)
 * @param type ACADEMIC (default) or STAFF_ONLY, e.g. Junior Secondary, IT, Senate, School Owner
 */
public record DepartmentRequestDTO(String name, Long headStaffId, String code, DepartmentType type) {

    public DepartmentRequestDTO(String name, Long headStaffId, String code) {
        this(name, headStaffId, code, null);
    }
}
