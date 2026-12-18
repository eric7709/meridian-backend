package com.app.meridian.user.services;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.exceptions.ConflictException;
import com.app.meridian.exceptions.ValidationFailure;
import com.app.meridian.user.User;
import com.app.meridian.user.UserEvents;
import com.app.meridian.user.UserRepository;
import com.app.meridian.user.dto.UserAccountRequestDTO;
import com.app.meridian.user.utils.UserMapper;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

/** Creates a login account with a BCrypt-hashed password. */
@Service
@RequiredArgsConstructor
public class CreateUserAccount {

    private final UserRepository userRepository;
    private final UserEvents userEvents;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final com.app.meridian.branch.BranchRepository branchRepository;
    private final UserCredentialsMailer credentialsMailer;
    private final com.app.meridian.auth.services.PasswordResetService passwordResetService;

    @Transactional
    public User create(UserAccountRequestDTO request) {
        ValidationUtils.requireNonNull(request, "Request body");
        ValidationUtils.requireNonNull(request.role(), "Role");
        String identifier = request.identifier();
        if ((request.role() == com.app.meridian.user.enums.Role.ADMIN
                || request.role() == com.app.meridian.user.enums.Role.SUPERADMIN)
                && (identifier == null || identifier.isBlank())) {
            String prefix = request.role() == com.app.meridian.user.enums.Role.SUPERADMIN ? "SA" : "ADM";
            do {
                identifier = prefix + java.util.UUID.randomUUID().toString().replace("-", "")
                        .substring(0, 10).toUpperCase(java.util.Locale.ROOT);
            } while (userRepository.identifierTaken(identifier));
        }
        ValidationUtils.requireNonBlank(identifier, "Identifier");
        ValidationUtils.requireNonBlank(request.email(), "Email");
        boolean generatedCredentialRole = request.role() == com.app.meridian.user.enums.Role.ADMIN
                || request.role() == com.app.meridian.user.enums.Role.PRINCIPAL
                || request.role() == com.app.meridian.user.enums.Role.SUPERADMIN;
        String initialPassword = request.password();
        if (initialPassword == null || initialPassword.isBlank()) {
            if (!generatedCredentialRole) ValidationUtils.requireNonBlank(initialPassword, "Password");
            initialPassword = com.app.meridian.user.utils.TemporaryPassword.generate();
        }
        ValidationUtils.requireNonBlank(request.fullName(), "Full name");
        com.app.meridian.user.utils.PasswordPolicy.validate(initialPassword);
        if (request.role() == com.app.meridian.user.enums.Role.SUPERADMIN
                && org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication()
                        .getAuthorities().stream().noneMatch(a -> a.getAuthority().equals("ROLE_SUPERADMIN"))) {
            throw new com.app.meridian.exceptions.ForbiddenException("Only a superadmin can do that");
        }
        if ((request.role() == com.app.meridian.user.enums.Role.ADMIN || request.role() == com.app.meridian.user.enums.Role.PRINCIPAL)
                && com.app.meridian.security.SecurityUtils.role() != com.app.meridian.user.enums.Role.ADMIN
                && com.app.meridian.security.SecurityUtils.role() != com.app.meridian.user.enums.Role.SUPERADMIN) {
            throw new com.app.meridian.exceptions.ForbiddenException("Only an admin or superadmin can create an admin account");
        }
        if (userRepository.identifierTaken(identifier.trim())) {
            throw new ConflictException("An account with this identifier already exists");
        }
        if (userRepository.emailTaken(request.email().trim())) {
            throw new ConflictException("An account with this email already exists");
        }
        User user = new User();
        user.setIdentifier(identifier.trim());
        user.setEmail(request.email().trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(initialPassword));
        user.setFullName(request.fullName().trim());
        user.setRole(request.role());
        user.setActive(request.active() == null ? Boolean.TRUE : request.active());
        if (request.role() != com.app.meridian.user.enums.Role.SUPERADMIN
                && request.role() != com.app.meridian.user.enums.Role.PRINCIPAL && request.branchId() != null) {
            var branch = branchRepository.findById(request.branchId())
                    .orElseThrow(() -> new com.app.meridian.exceptions.BadRequestException("Branch not found"));
            user.setBranchId(branch.getId());
        }
        User saved;
        try {
            saved = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // two requests for the same login ID or email at once: the database constraint decides
            throw new ConflictException("An account with this identifier or email already exists");
        }
        userEvents.broadcastCreated(userMapper.toResponse(saved));
        if (generatedCredentialRole && (request.password() == null || request.password().isBlank())) {
            final String generated = initialPassword;
            Runnable send = () -> {
                if (!credentialsMailer.send(saved.getEmail(), saved.getFullName(), saved.getIdentifier(), generated)) {
                    try { passwordResetService.request(saved.getEmail()); }
                    catch (RuntimeException ex) { org.slf4j.LoggerFactory.getLogger(CreateUserAccount.class).error("Could not issue password setup link for {}", saved.getEmail(), ex); }
                }
            };
            if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
                org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(new org.springframework.transaction.support.TransactionSynchronization() {
                    @Override public void afterCommit() { send.run(); }
                });
            } else send.run();
        }
        return saved;
    }
}
