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
import com.app.meridian.staff.Staff;
import com.app.meridian.staff.dto.StaffRegistrationRequestDTO;
import com.app.meridian.staff.dto.StaffRequestDTO;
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

    @Transactional
    public Staff register(StaffRegistrationRequestDTO request) {
        ValidationUtils.requireNonNull(request, "Request body");
        ValidationUtils.requireNonBlank(request.firstName(), "First name");
        ValidationUtils.requireNonBlank(request.lastName(), "Last name");
        ValidationUtils.requireNonBlank(request.email(), "Email");
        ValidationUtils.requireNonNull(request.staffRole(), "Role");

        Long branchId;
        if (SecurityUtils.isSuperAdmin()) {
            branchId = request.branchId();
            if (branchId == null) throw new BadRequestException("Select a branch before registering staff");
        } else {
            branchId = BranchContext.current();
            if (branchId <= 0) throw new BadRequestException("Your account is not assigned to a branch");
        }

        String staffNo = createStaff.nextStaffNo(branchId);
        String password = TemporaryPassword.generate();
        String fullName = Stream.of(request.firstName(), request.middleName(), request.lastName())
                .filter(part -> part != null && !part.isBlank())
                .map(String::trim)
                .reduce((a, b) -> a + " " + b).orElseThrow();
        String email = request.email().trim();

        // StaffRole and Role share the names TEACHER, ADMIN and IT_SUPPORT.
        var user = createUserAccount.create(new UserAccountRequestDTO(
                staffNo, email, password, fullName, Role.valueOf(request.staffRole().name()), true, branchId));

        Staff saved = createStaff.create(new StaffRequestDTO(
                staffNo, request.staffRole(), request.employmentType(), request.phone(), user.getId(),
                request.departmentId(), request.nationality(), request.stateOfOrigin(), request.lgaOfOrigin(),
                request.religion(), request.homeAddress()));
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
