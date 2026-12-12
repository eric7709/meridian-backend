package com.app.meridian.staff.dto;

import com.app.meridian.staff.enums.EmploymentType;
import com.app.meridian.staff.enums.StaffRole;

/**
 * Registers a staff member: login account + staff profile in one transaction.
 *
 * <p>There is deliberately no staff number and no password here. The staff number is generated
 * (and doubles as the login identifier) and the first password is generated and emailed.
 */
public record StaffRegistrationRequestDTO(
        String email,
        String firstName,
        String middleName,
        String lastName,
        StaffRole staffRole,
        EmploymentType employmentType,
        String phone,
        Long departmentId,
        Long branchId) {

    public StaffRegistrationRequestDTO(String email, String firstName, String middleName, String lastName,
            StaffRole staffRole, EmploymentType employmentType, String phone, Long departmentId) {
        this(email, firstName, middleName, lastName, staffRole, employmentType, phone, departmentId, null);
    }
}
