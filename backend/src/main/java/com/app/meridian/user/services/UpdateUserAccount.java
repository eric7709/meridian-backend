package com.app.meridian.user.services;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.exceptions.ConflictException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.user.User;
import com.app.meridian.user.UserEvents;
import com.app.meridian.user.UserRepository;
import com.app.meridian.user.dto.UserAccountRequestDTO;
import com.app.meridian.user.utils.UserMapper;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

/** Partial account update; a blank password means "keep the current one". */
@Service
@RequiredArgsConstructor
public class UpdateUserAccount {

    private final UserRepository userRepository;
    private final UserEvents userEvents;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final com.app.meridian.auth.services.TokenIssuer tokenIssuer;

    @Transactional
    public User update(Long id, UserAccountRequestDTO request) {
        ValidationUtils.requireNonNull(id, "User ID");
        ValidationUtils.requireNonNull(request, "Request body");
        User user = com.app.meridian.security.SecurityUtils.isSuperAdmin()
                ? userRepository.findAdministratorByIdAcrossAllBranches(id)
                        .orElseThrow(() -> new NotFoundException("Administrator not found"))
                : userRepository.findById(id)
                        .orElseThrow(() -> new NotFoundException("User not found"));
        var actor = com.app.meridian.security.SecurityUtils.principal();
        if (request.role() == com.app.meridian.user.enums.Role.SUPERADMIN
                && org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication()
                        .getAuthorities().stream().noneMatch(a -> a.getAuthority().equals("ROLE_SUPERADMIN"))) {
            throw new com.app.meridian.exceptions.ForbiddenException("Only a superadmin can do that");
        }
        var admin = com.app.meridian.user.enums.Role.ADMIN;
        // IT support may manage ordinary accounts, but must not be able to take over an admin
        // (change its password / email, or promote anyone to admin).
        if ((user.getRole() == admin || request.role() == admin) && actor.role() != admin) {
            throw new com.app.meridian.exceptions.ForbiddenException("Only an admin can change admin accounts");
        }
        if (request.active() != null && actor.role() != admin) {
            throw new com.app.meridian.exceptions.ForbiddenException("Only an admin can activate or deactivate accounts");
        }
        if (request.active() != null && !request.active() && actor.id().equals(id)) {
            throw new com.app.meridian.exceptions.BadRequestException("You cannot deactivate your own account");
        }
        boolean revoke = false;
        if (request.identifier() != null && !request.identifier().isBlank()) {
            if (userRepository.identifierTakenByAnother(request.identifier().trim(), id)) {
                throw new ConflictException("Another account already uses this identifier");
            }
            user.setIdentifier(request.identifier().trim());
        }
        if (request.email() != null && !request.email().isBlank()) {
            if (userRepository.emailTakenByAnother(request.email().trim(), id)) {
                throw new ConflictException("Another account already uses this email");
            }
            user.setEmail(request.email().trim().toLowerCase());
        }
        if (request.fullName() != null && !request.fullName().isBlank()) {
            user.setFullName(request.fullName().trim());
        }
        if (request.role() != null) {
            revoke |= request.role() != user.getRole();
            user.setRole(request.role());
        }
        if (request.active() != null) {
            revoke |= !request.active();
            user.setActive(request.active());
        }
        if (request.password() != null && !request.password().isBlank()) {
            com.app.meridian.user.utils.PasswordPolicy.validate(request.password());
            user.setPasswordHash(passwordEncoder.encode(request.password()));
            revoke = true;
        }
        User saved;
        try {
            saved = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // two requests for the same login ID or email at once: the database constraint decides
            throw new ConflictException("Another account already uses this identifier or email");
        }
        if (revoke) {
            tokenIssuer.revokeAllForUser(saved.getId());
        }
        userEvents.broadcastUpdated(userMapper.toResponse(saved));
        return saved;
    }
}
