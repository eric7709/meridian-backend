package com.app.meridian.student.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.app.meridian.student.Student;
import com.app.meridian.student.StudentEvents;
import com.app.meridian.student.StudentGuardian;
import com.app.meridian.student.StudentRepository;
import com.app.meridian.student.dto.GuardianRequestDTO;
import com.app.meridian.student.dto.StudentRequestDTO;
import com.app.meridian.student.enums.Gender;
import com.app.meridian.student.enums.GuardianTitle;
import com.app.meridian.student.utils.StudentMapper;
import com.app.meridian.user.User;
import com.app.meridian.user.UserRepository;
import com.app.meridian.utils.EntityResolver;

class UpdateStudentTest {

    @Test
    void updatesRegistrationDetailsAndReplacesGuardians() {
        EntityResolver entityResolver = mock(EntityResolver.class);
        StudentRepository students = mock(StudentRepository.class);
        UserRepository users = mock(UserRepository.class);
        StudentEvents events = mock(StudentEvents.class);
        StudentMapper mapper = mock(StudentMapper.class);

        User user = new User();
        user.setId(7L);
        user.setEmail("old@example.test");
        user.setFullName("Old Name");
        Student student = new Student();
        student.setId(3L);
        student.setUser(user);
        StudentGuardian oldGuardian = new StudentGuardian();
        oldGuardian.setStudent(student);
        oldGuardian.setTitle(GuardianTitle.GUARDIAN);
        oldGuardian.setFullName("Old Guardian");
        oldGuardian.setPhone("000");
        student.getGuardians().add(oldGuardian);

        when(students.findById(3L)).thenReturn(Optional.of(student));
        when(students.save(student)).thenReturn(student);
        when(users.emailTakenByAnother("adaeze@example.test", 7L)).thenReturn(false);

        StudentRequestDTO request = new StudentRequestDTO(
                null, Gender.FEMALE, LocalDate.of(2010, 4, 12), "08012345678", null, null,
                null, null, null, "Adaeze", "Ngozi", "Obi", "adaeze@example.test",
                null, false, "Nigerian", "Lagos", "Ikeja", "Christianity", "1 School Road",
                "O+", "AA", "None", "Previous School",
                List.of(new GuardianRequestDTO(GuardianTitle.MOTHER, "Ngozi Obi", "08087654321",
                        "guardian@example.test", "Teacher", "2 Home Road")));

        Student updated = new UpdateStudent(entityResolver, students, users, events, mapper).update(3L, request);

        assertThat(updated.getUser().getFullName()).isEqualTo("Adaeze Ngozi Obi");
        assertThat(updated.getUser().getEmail()).isEqualTo("adaeze@example.test");
        assertThat(updated.getNationality()).isEqualTo("Nigerian");
        assertThat(updated.getHomeAddress()).isEqualTo("1 School Road");
        assertThat(updated.getGuardians()).hasSize(1);
        assertThat(updated.getGuardians().get(0).getFullName()).isEqualTo("Ngozi Obi");
        assertThat(updated.getGuardians().get(0).getOccupation()).isEqualTo("Teacher");
        assertThat(updated.getGuardianName()).isEqualTo("Ngozi Obi");
        assertThat(updated.getGuardianPhone()).isEqualTo("08087654321");
    }
}
