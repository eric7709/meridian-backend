package com.app.meridian.staff.dto;

import com.app.meridian.staff.enums.EmploymentType;
import com.app.meridian.staff.enums.StaffRole;

/** Registers the login account and the complete staff profile in one transaction. */
public record StaffRegistrationRequestDTO(
        String email, String firstName, String middleName, String lastName,
        StaffRole staffRole, EmploymentType employmentType, String phone,
        Long departmentId, Long branchId, String nationality, String stateOfOrigin,
        String lgaOfOrigin, String religion, String homeAddress) {

    public StaffRegistrationRequestDTO(String email, String firstName, String middleName, String lastName,
            StaffRole staffRole, EmploymentType employmentType, String phone, Long departmentId, Long branchId) {
        this(email, firstName, middleName, lastName, staffRole, employmentType, phone, departmentId, branchId,
                null, null, null, null, null);
    }

    public StaffRegistrationRequestDTO(String email, String firstName, String middleName, String lastName,
            StaffRole staffRole, EmploymentType employmentType, String phone, Long departmentId) {
        this(email, firstName, middleName, lastName, staffRole, employmentType, phone, departmentId, null);
    }
}
