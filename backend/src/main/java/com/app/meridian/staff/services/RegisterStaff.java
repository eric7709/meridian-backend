package com.app.meridian.staff.services;

import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.app.meridian.auth.services.PasswordResetService;
import com.app.meridian.branch.BranchContext;
import com.app.meridian.security.SecurityUtils;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.ForbiddenException;
import com.app.meridian.staff.Staff;
import com.app.meridian.staff.dto.StaffRegistrationRequestDTO;
import com.app.meridian.staff.dto.StaffRequestDTO;
import com.app.meridian.staff.enums.StaffRole;
import com.app.meridian.user.dto.UserAccountRequestDTO;
import com.app.meridian.user.enums.Role;
import com.app.meridian.user.services.CreateUserAccount;
import com.app.meridian.user.utils.TemporaryPassword;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Atomic staff registration: generated staff number + login account + staff profile.
 *
 * <p>The staff member never gets to choose a password: one is generated, stored hashed, and emailed
 * after the transaction commits (so a rolled-back registration never mails anyone).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RegisterStaff {

    private final CreateUserAccount createUserAccount;
    private final CreateStaff createStaff;
    private final StaffCredentialsMailer credentialsMailer;
    private final PasswordResetService passwordResetService;
    private final com.app.meridian.media.ImageUrlPolicy imageUrlPolicy;

    @Transactional
    public Staff register(StaffRegistrationRequestDTO request) {
        ValidationUtils.requireNonNull(request, "Request body");
        ValidationUtils.requireNonBlank(request.firstName(), "First name");
        ValidationUtils.requireNonBlank(request.lastName(), "Last name");
        ValidationUtils.requireNonBlank(request.email(), "Email");
        ValidationUtils.requireNonNull(request.staffRole(), "Role");
        ValidationUtils.requireNonBlank(request.nationality(), "Nationality");
        ValidationUtils.requireNonBlank(request.stateOfOrigin(), "State of origin");
        ValidationUtils.requireNonBlank(request.lgaOfOrigin(), "Local government area of origin");
        ValidationUtils.requireNonBlank(request.hometown(), "Hometown (town or village of origin)");
        ValidationUtils.requireNonBlank(request.placeOfBirth(), "Place of birth");
        ValidationUtils.requireNonBlank(request.religion(), "Religion");
        ValidationUtils.requireNonBlank(request.homeAddress(), "Residential address");
        ValidationUtils.requireNonBlank(request.residentialCity(), "City / town of residence");
        ValidationUtils.requireNonBlank(request.residentialLga(), "Local government area of residence");
        ValidationUtils.requireNonBlank(request.residentialState(), "State of residence");

        boolean superAdminAccount = Boolean.TRUE.equals(request.superAdmin());
        // Every staff member sits in a unit (teachers in an academic department, admins in Senate, IT support
        // in IT), so the form always sends one. A super administrator belongs to no unit.
        if (!superAdminAccount) {
            ValidationUtils.requireNonNull(request.departmentId(), "Department");
        }
        String imageUrl = imageUrlPolicy.clean(request.imageUrl());
        Long branchId;
        String staffNo;
        if (superAdminAccount) {
            // A super administrator belongs to no branch; only another superadmin may create one.
            if (!SecurityUtils.isSuperAdmin()) {
                throw new ForbiddenException("Only a superadmin can register a super administrator");
            }
            branchId = null;
            staffNo = createStaff.nextSuperAdminStaffNo();
        } else {
            if (SecurityUtils.isSuperAdmin()) {
                branchId = request.branchId();
                if (branchId == null) throw new BadRequestException("Select a branch before registering staff");
            } else {
                branchId = BranchContext.current();
                if (branchId <= 0) throw new BadRequestException("Your account is not assigned to a branch");
            }
            staffNo = createStaff.nextStaffNo(branchId);
        }
        String password = TemporaryPassword.generate();
        String fullName = Stream.of(request.firstName(), request.middleName(), request.lastName())
                .filter(part -> part != null && !part.isBlank())
                .map(String::trim)
                .reduce((a, b) -> a + " " + b).orElseThrow();
        String email = request.email().trim();

        // StaffRole and Role share the names TEACHER, ADMIN and IT_SUPPORT.
        Role accountRole = superAdminAccount ? Role.SUPERADMIN : Role.valueOf(request.staffRole().name());
        var user = createUserAccount.create(new UserAccountRequestDTO(
                staffNo, email, password, fullName, accountRole, true, branchId));
        user.setImageUrl(imageUrl);

        // a super administrator's staff profile carries the ADMIN role (the account role says SUPERADMIN)
        StaffRole profileRole = superAdminAccount ? StaffRole.ADMIN : request.staffRole();
        Staff saved = createStaff.create(new StaffRequestDTO(
                staffNo, profileRole, request.employmentType(), request.phone(), user.getId(),
                request.departmentId(), request.nationality(), request.stateOfOrigin(), request.lgaOfOrigin(),
                request.religion(), request.homeAddress(), request.placeOfBirth(), request.hometown(),
                request.residentialState(), request.residentialLga(),
                request.residentialCity()));
        sendLoginDetailsAfterCommit(email, fullName, staffNo, password);
        return saved;
    }

    /** Mail only once the staff member really exists; if no mail went out, fall back to the reset link. */
    private void sendLoginDetailsAfterCommit(String email, String fullName, String staffNo, String password) {
        Runnable send = () -> {
            boolean sent = credentialsMailer.send(email, fullName, staffNo, password);
            if (!sent) {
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
