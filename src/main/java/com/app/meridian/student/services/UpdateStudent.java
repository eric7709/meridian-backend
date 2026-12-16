package com.app.meridian.student.services;

import java.util.List;
import java.util.stream.Stream;
import com.app.meridian.department.Department;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.ConflictException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.student.Student;
import com.app.meridian.student.StudentEvents;
import com.app.meridian.student.StudentGuardian;
import com.app.meridian.student.StudentRepository;
import com.app.meridian.student.dto.GuardianRequestDTO;
import com.app.meridian.student.dto.StudentRequestDTO;
import com.app.meridian.student.utils.StudentMapper;
import com.app.meridian.user.User;
import com.app.meridian.user.UserRepository;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Applies only the fields present in the request; everything else is left alone. */
@Service
@RequiredArgsConstructor
public class UpdateStudent {

    private final EntityResolver entityResolver;
    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final StudentEvents studentEvents;
    private final StudentMapper studentMapper;

    @Transactional
    public Student update(Long id, StudentRequestDTO request) {
        ValidationUtils.requireNonNull(id, "Student ID");
        ValidationUtils.requireNonNull(request, "Request body");
        Student entity = studentRepository.findById(id.longValue())
                .orElseThrow(() -> new NotFoundException("Student not found"));
        User user = entity.getUser();
        if (request.userId() != null) {
            entity.setUser(entityResolver.resolveUser(request.userId()));
            user = entity.getUser();
        }
        if (request.currentClassId() != null) {
            entity.setCurrentClass(entityResolver.resolveClassRoom(request.currentClassId()));
        }

        if (hasName(request)) {
            ValidationUtils.requireNonBlank(request.firstName(), "First name");
            ValidationUtils.requireNonBlank(request.lastName(), "Last name");
            user.setFullName(Stream.of(request.firstName(), request.middleName(), request.lastName())
                    .filter(part -> part != null && !part.isBlank())
                    .map(part -> part.trim())
                    .reduce((first, next) -> first + " " + next)
                    .orElseThrow());
        }
        if (request.email() != null && !request.email().isBlank()) {
            String email = request.email().trim();
            if (userRepository.emailTakenByAnother(email, user.getId())) {
                throw new ConflictException("A user with this email already exists");
            }
            user.setEmail(email);
        }
        if (request.studentNo() != null && !request.studentNo().isBlank()) {
            if (studentRepository.existsByStudentNoIgnoreCaseAndIdNot(request.studentNo().trim(), id)) {
                throw new ConflictException("Student with this studentNo already exists");
            }
            entity.setStudentNo(request.studentNo().trim());
        }
        if (request.gender() != null) {
            entity.setGender(request.gender());
        }
        if (request.dob() != null) {
            entity.setDob(request.dob());
        }
        if (request.phone() != null) {
            entity.setPhone(ValidationUtils.trimOrNull(request.phone()));
        }
        if (request.guardianName() != null) {
            entity.setGuardianName(ValidationUtils.trimOrNull(request.guardianName()));
        }
        if (request.guardianPhone() != null) {
            entity.setGuardianPhone(ValidationUtils.trimOrNull(request.guardianPhone()));
        }
        if (request.clearDepartment()) {
            throw new BadRequestException("A student must belong to a department");
        } else if (request.departmentId() != null) {
            Department department = entityResolver.resolveDepartment(request.departmentId());
            if (department != null
                    && department.getType() == com.app.meridian.department.enums.DepartmentType.STAFF_ONLY) {
                throw new BadRequestException("Students cannot be placed in a staff-only department");
            }
            entity.setDepartment(department);
        }
        ValidationUtils.requireNonBlankIfPresent(request.nationality(), "Nationality");
        ValidationUtils.requireNonBlankIfPresent(request.stateOfOrigin(), "State of origin");
        ValidationUtils.requireNonBlankIfPresent(request.lgaOfOrigin(), "Local government area of origin");
        ValidationUtils.requireNonBlankIfPresent(request.hometown(), "Hometown (town or village of origin)");
        ValidationUtils.requireNonBlankIfPresent(request.placeOfBirth(), "Place of birth");
        ValidationUtils.requireNonBlankIfPresent(request.religion(), "Religion");
        ValidationUtils.requireNonBlankIfPresent(request.homeAddress(), "Home address");
        ValidationUtils.requireNonBlankIfPresent(request.residentialCity(), "City / town of residence");
        ValidationUtils.requireNonBlankIfPresent(request.residentialLga(), "Local government area of residence");
        ValidationUtils.requireNonBlankIfPresent(request.residentialState(), "State of residence");
        if (request.nationality() != null) {
            entity.setNationality(ValidationUtils.trimOrNull(request.nationality()));
        }
        if (request.stateOfOrigin() != null) {
            entity.setStateOfOrigin(ValidationUtils.trimOrNull(request.stateOfOrigin()));
        }
        if (request.lgaOfOrigin() != null) {
            entity.setLgaOfOrigin(ValidationUtils.trimOrNull(request.lgaOfOrigin()));
        }
        if (request.religion() != null) {
            entity.setReligion(ValidationUtils.trimOrNull(request.religion()));
        }
        if (request.homeAddress() != null) {
            entity.setHomeAddress(ValidationUtils.trimOrNull(request.homeAddress()));
        }
        if (request.placeOfBirth() != null) {
            entity.setPlaceOfBirth(ValidationUtils.trimOrNull(request.placeOfBirth()));
        }
        if (request.hometown() != null) {
            entity.setHometown(ValidationUtils.trimOrNull(request.hometown()));
        }
        if (request.residentialState() != null) {
            entity.setResidentialState(ValidationUtils.trimOrNull(request.residentialState()));
        }
        if (request.residentialLga() != null) {
            entity.setResidentialLga(ValidationUtils.trimOrNull(request.residentialLga()));
        }
        if (request.residentialCity() != null) {
            entity.setResidentialCity(ValidationUtils.trimOrNull(request.residentialCity()));
        }
        if (request.bloodGroup() != null) {
            entity.setBloodGroup(ValidationUtils.trimOrNull(request.bloodGroup()));
        }
        if (request.genotype() != null) {
            entity.setGenotype(ValidationUtils.trimOrNull(request.genotype()));
        }
        if (request.medicalNotes() != null) {
            entity.setMedicalNotes(ValidationUtils.trimOrNull(request.medicalNotes()));
        }
        if (request.previousSchool() != null) {
            entity.setPreviousSchool(ValidationUtils.trimOrNull(request.previousSchool()));
        }
        if (request.guardians() != null) {
            updateGuardians(entity, request.guardians());
        }
        if (request.status() != null) {
            entity.setStatus(request.status());
        }

        Student saved = studentRepository.save(entity);
        studentEvents.broadcastUpdated(studentMapper.toResponse(saved));
        return saved;
    }

    private static boolean hasName(StudentRequestDTO request) {
        return request.firstName() != null || request.middleName() != null || request.lastName() != null;
    }

    private static void updateGuardians(Student student, List<GuardianRequestDTO> guardians) {
        ValidationUtils.requireNotEmpty(guardians, "At least one parent or guardian");
        guardians.forEach(guardian -> {
            ValidationUtils.requireNonNull(guardian, "Parent / guardian");
            ValidationUtils.requireNonNull(guardian.title(), "Parent / guardian title");
            ValidationUtils.requireNonBlank(guardian.fullName(), "Parent / guardian full name");
            ValidationUtils.requireNonBlank(guardian.phone(), "Parent / guardian phone number");
        });

        student.getGuardians().clear();
        for (GuardianRequestDTO request : guardians) {
            StudentGuardian guardian = new StudentGuardian();
            guardian.setStudent(student);
            guardian.setTitle(request.title());
            guardian.setFullName(request.fullName().trim());
            guardian.setPhone(request.phone().trim());
            guardian.setEmail(ValidationUtils.trimOrNull(request.email()));
            guardian.setOccupation(ValidationUtils.trimOrNull(request.occupation()));
            guardian.setAddress(ValidationUtils.trimOrNull(request.address()));
            student.getGuardians().add(guardian);
        }
        GuardianRequestDTO first = guardians.get(0);
        student.setGuardianName(first.fullName().trim());
        student.setGuardianPhone(first.phone().trim());
    }
}
