package com.app.meridian.student.dto;

import java.time.LocalDate;
import java.util.List;
import com.app.meridian.student.enums.Gender;
import com.app.meridian.student.enums.StudentStatus;
/** Payload accepted by create and update. Update only applies non-null fields. */
public record StudentRequestDTO(
        String studentNo,
        Gender gender,
        LocalDate dob,
        String phone,
        String guardianName,
        String guardianPhone,
        StudentStatus status,
        Long userId,
        Long currentClassId,
        String firstName,
        String middleName,
        String lastName,
        String email,
        Long departmentId,
        boolean clearDepartment,
        String nationality,
        String stateOfOrigin,
        String lgaOfOrigin,
        String religion,
        String homeAddress,
        String bloodGroup,
        String genotype,
        String medicalNotes,
        String previousSchool,
        List<GuardianRequestDTO> guardians,
        String placeOfBirth,
        String hometown,
        String residentialState,
        String residentialLga,
        String residentialCity) {

    /** Older callers that do not send the extra origin / residence details. */
    public StudentRequestDTO(String studentNo, Gender gender, LocalDate dob, String phone, String guardianName,
            String guardianPhone, StudentStatus status, Long userId, Long currentClassId, String firstName,
            String middleName, String lastName, String email, Long departmentId, boolean clearDepartment,
            String nationality, String stateOfOrigin, String lgaOfOrigin, String religion, String homeAddress,
            String bloodGroup, String genotype, String medicalNotes, String previousSchool,
            List<GuardianRequestDTO> guardians) {
        this(studentNo, gender, dob, phone, guardianName, guardianPhone, status, userId, currentClassId, firstName,
                middleName, lastName, email, departmentId, clearDepartment, nationality, stateOfOrigin, lgaOfOrigin,
                religion, homeAddress, bloodGroup, genotype, medicalNotes, previousSchool, guardians,
                null, null, null, null, null);
    }
}
