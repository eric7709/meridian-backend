package com.app.meridian.student.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.department.Department;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.ConflictException;
import com.app.meridian.student.AdmissionSequence;
import com.app.meridian.student.AdmissionSequenceRepository;
import com.app.meridian.student.StudentRepository;

import lombok.RequiredArgsConstructor;

/**
 * Builds admission numbers like {@code 2022514135}:
 * <ul>
 *   <li>{@code 2022} - the year of admission,</li>
 *   <li>{@code 514} - the code of the student's department,</li>
 *   <li>{@code 135} - the serial of the student within that department for that year.</li>
 * </ul>
 * Serials are handed out from a locked counter row, so concurrent registrations never collide.
 * It joins the registration's transaction: if registration fails, the serial is not burnt.
 */
@Service
@RequiredArgsConstructor
public class AdmissionNumberGenerator {

    private static final int MAX_SERIAL = 999;

    /** Middle part of the number for students who belong to no department (e.g. junior secondary). */
    public static final String NO_DEPARTMENT_CODE = "000";

    private final AdmissionSequenceRepository sequenceRepository;
    private final StudentRepository studentRepository;

    @Transactional(propagation = Propagation.REQUIRED)
    public String next(Department department, int year) {
        String code;
        if (department == null) {
            code = NO_DEPARTMENT_CODE; // junior classes have no department
        } else {
            code = department.getCode();
            if (code == null || code.isBlank()) {
                throw new BadRequestException("The " + department.getName()
                        + " department has no code yet. Give it a 3-digit code on the Departments page first.");
            }
        }
        AdmissionSequence sequence = sequenceRepository.lockByYearAndCode(year, code)
                .orElseGet(() -> startSequence(year, code));
        int serial = sequence.getLastSerial() + 1;
        if (serial > MAX_SERIAL) {
            throw new ConflictException("Department " + code + " has already admitted " + MAX_SERIAL
                    + " students for " + year + "; no more admission numbers are available for that year");
        }
        sequence.setLastSerial(serial);
        sequenceRepository.save(sequence);
        return "%d%s%03d".formatted(year, code, serial);
    }

    /** First student of the year in this department: carry on after any numbers that already exist. */
    private AdmissionSequence startSequence(int year, String code) {
        String prefix = "%d%s".formatted(year, code);
        // Look across every branch: the number is unique school-wide (it is also the student's login ID).
        int highest = studentRepository.highestStudentNoInAnyBranch(prefix, prefix.length() + 3)
                .filter(number -> number.matches("\\d+"))
                .map(number -> Integer.parseInt(number.substring(prefix.length())))
                .orElse(0);
        AdmissionSequence sequence = new AdmissionSequence();
        sequence.setAdmissionYear(year);
        sequence.setDepartmentCode(code);
        sequence.setLastSerial(highest);
        return sequenceRepository.saveAndFlush(sequence);
    }
}
