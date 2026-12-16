package com.app.meridian.staff.dto;

import com.app.meridian.staff.enums.EmploymentType;
import com.app.meridian.staff.enums.StaffRole;

/** Payload accepted by create and update. Null fields are left unchanged on update. */
public record StaffRequestDTO(String staffNo, StaffRole staffRole, EmploymentType employmentType, String phone,
        Long userId, Long departmentId, String nationality, String stateOfOrigin, String lgaOfOrigin,
        String religion, String homeAddress, String placeOfBirth, String hometown,
        String residentialState, String residentialLga, String residentialCity) {
    public StaffRequestDTO(String staffNo, StaffRole staffRole, EmploymentType employmentType, String phone,
            Long userId, Long departmentId) {
        this(staffNo, staffRole, employmentType, phone, userId, departmentId, null, null, null, null, null,
                null, null, null, null, null);
    }
}
