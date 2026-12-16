package com.app.meridian.student.dto;

import java.time.LocalDate;
import java.util.List;
import com.app.meridian.student.enums.Gender;

/**
 * Registers a student: login account + student profile + parents/guardians in one transaction.
 *
 * <p>There is deliberately no admission number and no password here. The admission number is
 * generated from the admission year, the department code and a serial, and the first password is
 * generated and emailed to the student.
 */
public record StudentRegistrationRequestDTO(
        String email,
        String firstName,
        String middleName,
        String lastName,
        Gender gender,
        LocalDate dob,
        String phone,
        Long departmentId,
        Integer admissionYear,
        String nationality,
        String stateOfOrigin,
        String lgaOfOrigin,
        String religion,
        String homeAddress,
        String placeOfBirth,
        String hometown,
        String residentialState,
        String residentialLga,
        String residentialCity,
        String bloodGroup,
        String genotype,
        String medicalNotes,
        String previousSchool,
        List<GuardianRequestDTO> guardians,
        /** Link of a photo already uploaded to image storage; optional. */
        String imageUrl) {
}
