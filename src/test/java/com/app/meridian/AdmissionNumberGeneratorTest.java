package com.app.meridian;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.app.meridian.student.AdmissionSequence;
import com.app.meridian.student.AdmissionSequenceRepository;
import com.app.meridian.student.StudentRepository;
import com.app.meridian.student.services.AdmissionNumberGenerator;

/**
 * Admission numbers are unique school-wide. When a department's counter is first created it must carry on
 * after the highest number held by ANY branch, otherwise a new branch restarts at 001 and collides.
 */
class AdmissionNumberGeneratorTest {

    @Test
    void aNewCounterContinuesAfterNumbersHeldByOtherBranches() {
        AdmissionSequenceRepository sequences = mock(AdmissionSequenceRepository.class);
        StudentRepository students = mock(StudentRepository.class);
        when(sequences.lockByYearAndCode(2026, "000")).thenReturn(Optional.empty());
        when(sequences.saveAndFlush(any(AdmissionSequence.class))).thenAnswer(call -> call.getArgument(0));
        when(students.highestStudentNoInAnyBranch("2026000", 10)).thenReturn(Optional.of("2026000005"));

        String number = new AdmissionNumberGenerator(sequences, students).next(null, 2026);

        assertThat(number).isEqualTo("2026000006");
        verify(students).highestStudentNoInAnyBranch("2026000", 10);
    }

    @Test
    void anEmptyDepartmentStartsAtOne() {
        AdmissionSequenceRepository sequences = mock(AdmissionSequenceRepository.class);
        StudentRepository students = mock(StudentRepository.class);
        when(sequences.lockByYearAndCode(2026, "000")).thenReturn(Optional.empty());
        when(sequences.saveAndFlush(any(AdmissionSequence.class))).thenAnswer(call -> call.getArgument(0));
        when(students.highestStudentNoInAnyBranch("2026000", 10)).thenReturn(Optional.empty());

        assertThat(new AdmissionNumberGenerator(sequences, students).next(null, 2026)).isEqualTo("2026000001");
    }
}
