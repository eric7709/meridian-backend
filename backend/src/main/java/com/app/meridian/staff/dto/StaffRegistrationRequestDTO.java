package com.app.meridian.staff.dto;

import com.app.meridian.staff.enums.EmploymentType;
import com.app.meridian.staff.enums.StaffRole;

/**
 * Registers the login account and the complete staff profile in one transaction.
 *
 * <p>
 * {@code superAdmin} (superadmin callers only) makes the new account a Super Administrator instead of
 * a branch account: no branch, a "MAIN" staff number, and a staff profile with the ADMIN role.
 */
public record StaffRegistrationRequestDTO(
        String email, String firstName, String middleName, String lastName,
        StaffRole staffRole, EmploymentType employmentType, String phone,
        Long departmentId, Long branchId, String nationality, String stateOfOrigin,
        String lgaOfOrigin, String religion, String homeAddress, String placeOfBirth, String hometown,
        String residentialState, String residentialLga, String residentialCity,
        Boolean superAdmin,
        /** Link of a photo already uploaded to image storage; optional. */
        String imageUrl) {

    public StaffRegistrationRequestDTO(String email, String firstName, String middleName, String lastName,
            StaffRole staffRole, EmploymentType employmentType, String phone, Long departmentId, Long branchId) {
        this(email, firstName, middleName, lastName, staffRole, employmentType, phone, departmentId, branchId,
                null, null, null, null, null, null, null, null, null, null, null, null);
    }

    public StaffRegistrationRequestDTO(String email, String firstName, String middleName, String lastName,
            StaffRole staffRole, EmploymentType employmentType, String phone, Long departmentId) {
        this(email, firstName, middleName, lastName, staffRole, employmentType, phone, departmentId, null);
    }
}
