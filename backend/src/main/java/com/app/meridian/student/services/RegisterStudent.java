package com.app.meridian.student.services;

import java.util.List;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.auth.services.PasswordResetService;
import com.app.meridian.config.SchoolCalendar;
import com.app.meridian.branch.BranchContext;
import com.app.meridian.department.Department;
import com.app.meridian.media.ImageUrlPolicy;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.student.Student;
import com.app.meridian.student.StudentEvents;
import com.app.meridian.student.StudentGuardian;
import com.app.meridian.student.StudentRepository;
import com.app.meridian.student.dto.GuardianRequestDTO;
import com.app.meridian.student.dto.StudentRegistrationRequestDTO;
import com.app.meridian.student.enums.StudentStatus;
import com.app.meridian.student.utils.StudentMapper;
import com.app.meridian.user.dto.UserAccountRequestDTO;
import com.app.meridian.user.enums.Role;
import com.app.meridian.user.services.CreateUserAccount;
import com.app.meridian.user.utils.TemporaryPassword;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Atomic student registration: generated admission number + login account + profile + guardians.
 * Initial class placement stays a separate workflow (Enrolments).
 *
 * <p>The student never gets to choose a password: one is generated, stored hashed, and emailed after
 * the transaction commits (so a rolled-back registration never mails anyone).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RegisterStudent {

    private final EntityResolver entityResolver;
    private final CreateUserAccount createUserAccount;
    private final AdmissionNumberGenerator admissionNumberGenerator;
    private final StudentRepository studentRepository;
    private final StudentEvents studentEvents;
    private final StudentMapper studentMapper;
    private final StudentCredentialsMailer credentialsMailer;
    private final PasswordResetService passwordResetService;
    private final SchoolCalendar schoolCalendar;
    private final ImageUrlPolicy imageUrlPolicy;

    @Transactional
    public Student register(StudentRegistrationRequestDTO request) {
        ValidationUtils.requireNonNull(request, "Request body");
        ValidationUtils.requireNonBlank(request.firstName(), "First name");
        ValidationUtils.requireNonBlank(request.lastName(), "Last name");
        ValidationUtils.requireNonBlank(request.email(), "Email");
        ValidationUtils.requireNonNull(request.gender(), "Gender");
        ValidationUtils.requireNonNull(request.dob(), "Date of birth");
        // A student always belongs to a department: it sets their admission number and what they study.
        ValidationUtils.requireNonNull(request.departmentId(), "Department");
        ValidationUtils.requireNonBlank(request.nationality(), "Nationality");
        ValidationUtils.requireNonBlank(request.stateOfOrigin(), "State of origin");
        ValidationUtils.requireNonBlank(request.lgaOfOrigin(), "Local government area of origin");
        ValidationUtils.requireNonBlank(request.hometown(), "Hometown (town or village of origin)");
        ValidationUtils.requireNonBlank(request.placeOfBirth(), "Place of birth");
        ValidationUtils.requireNonBlank(request.religion(), "Religion");
        ValidationUtils.requireNonBlank(request.homeAddress(), "Home address");
        ValidationUtils.requireNonBlank(request.residentialCity(), "City / town of residence");
        ValidationUtils.requireNonBlank(request.residentialLga(), "Local government area of residence");
        ValidationUtils.requireNonBlank(request.residentialState(), "State of residence");
        List<GuardianRequestDTO> guardians = request.guardians() == null ? List.of() : request.guardians();
        ValidationUtils.requireNotEmpty(guardians, "At least one parent or guardian");
        guardians.forEach(this::requireGuardian);

        // A branch admin registers into their own branch. A superadmin's accounts are not stamped
        // automatically (they may place an account in any branch), so the branch chosen in the top bar
        // or on the form has to be passed on explicitly, exactly as staff registration does.
        long branchId = BranchContext.current();
        if (branchId <= 0) {
            throw new BadRequestException("Select a branch before registering a student");
        }
        String imageUrl = imageUrlPolicy.clean(request.imageUrl());
        Department department = entityResolver.resolveDepartment(request.departmentId());
        if (department != null && department.getType() == com.app.meridian.department.enums.DepartmentType.STAFF_ONLY) {
            throw new BadRequestException(department.getName() + " is a staff-only department. Students cannot be placed in it.");
        }
        int year = admissionYear(request.admissionYear());
        String admissionNo = admissionNumberGenerator.next(department, year);
        String password = TemporaryPassword.generate();
        String fullName = Stream.of(request.firstName(), request.middleName(), request.lastName())
                .filter(part -> part != null && !part.isBlank())
                .map(String::trim)
                .reduce((a, b) -> a + " " + b).orElseThrow();
        String email = request.email().trim();

        var user = createUserAccount.create(
                new UserAccountRequestDTO(admissionNo, email, password, fullName, Role.STUDENT, true, branchId));
        user.setImageUrl(imageUrl);

        Student student = new Student();
        student.setUser(user);
        student.setStudentNo(admissionNo);
        student.setAdmissionYear(year);
        student.setDepartment(department);
        student.setStatus(StudentStatus.ACTIVE);
        student.setGender(request.gender());
        student.setDob(request.dob());
        student.setPhone(ValidationUtils.trimOrNull(request.phone()));
        student.setNationality(ValidationUtils.trimOrNull(request.nationality()));
        student.setStateOfOrigin(ValidationUtils.trimOrNull(request.stateOfOrigin()));
        student.setLgaOfOrigin(ValidationUtils.trimOrNull(request.lgaOfOrigin()));
        student.setReligion(ValidationUtils.trimOrNull(request.religion()));
        student.setHomeAddress(ValidationUtils.trimOrNull(request.homeAddress()));
        student.setPlaceOfBirth(ValidationUtils.trimOrNull(request.placeOfBirth()));
        student.setHometown(ValidationUtils.trimOrNull(request.hometown()));
        student.setResidentialState(ValidationUtils.trimOrNull(request.residentialState()));
        student.setResidentialLga(ValidationUtils.trimOrNull(request.residentialLga()));
        student.setResidentialCity(ValidationUtils.trimOrNull(request.residentialCity()));
        student.setBloodGroup(ValidationUtils.trimOrNull(request.bloodGroup()));
        student.setGenotype(ValidationUtils.trimOrNull(request.genotype()));
        student.setMedicalNotes(ValidationUtils.trimOrNull(request.medicalNotes()));
        student.setPreviousSchool(ValidationUtils.trimOrNull(request.previousSchool()));
        for (GuardianRequestDTO g : guardians) {
            StudentGuardian guardian = new StudentGuardian();
            guardian.setStudent(student);
            guardian.setTitle(g.title());
            guardian.setFullName(g.fullName().trim());
            guardian.setPhone(g.phone().trim());
            guardian.setEmail(ValidationUtils.trimOrNull(g.email()));
            guardian.setOccupation(ValidationUtils.trimOrNull(g.occupation()));
            guardian.setAddress(ValidationUtils.trimOrNull(g.address()));
            student.getGuardians().add(guardian);
        }
        // the older single-guardian columns stay filled (first guardian) so existing screens keep working
        GuardianRequestDTO first = guardians.get(0);
        student.setGuardianName(first.fullName().trim());
        student.setGuardianPhone(first.phone().trim());

        Student saved = studentRepository.save(student);
        studentEvents.broadcastCreated(studentMapper.toResponse(saved));
        sendLoginDetailsAfterCommit(email, fullName, admissionNo, password);
        return saved;
    }

    private void requireGuardian(GuardianRequestDTO guardian) {
        ValidationUtils.requireNonNull(guardian, "Parent / guardian");
        ValidationUtils.requireNonNull(guardian.title(), "Parent / guardian title");
        ValidationUtils.requireNonBlank(guardian.fullName(), "Parent / guardian full name");
        ValidationUtils.requireNonBlank(guardian.phone(), "Parent / guardian phone number");
    }

    private int admissionYear(Integer requested) {
        int thisYear = schoolCalendar.today().getYear();
        int year = requested == null ? thisYear : requested;
        if (year < 2000 || year > thisYear + 1) {
            throw new BadRequestException("Admission year must be between 2000 and " + (thisYear + 1));
        }
        return year;
    }

    /** Mail only once the student really exists; if no mail went out, fall back to the reset link. */
    private void sendLoginDetailsAfterCommit(String email, String fullName, String admissionNo, String password) {
        Runnable send = () -> {
            boolean sent = credentialsMailer.send(email, fullName, admissionNo, password);
            if (!sent) {
                // lets the student set their own password from a link instead (logged when SMTP is off)
                try {
                    passwordResetService.request(email);
                } catch (RuntimeException e) {
                    log.error("Could not issue a password setup link for {}", email, e);
                }
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }
}
