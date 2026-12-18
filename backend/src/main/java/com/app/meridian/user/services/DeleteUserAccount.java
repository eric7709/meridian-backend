package com.app.meridian.user.services;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.auth.services.TokenIssuer;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.ConflictException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.user.UserEvents;
import com.app.meridian.user.UserRepository;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

/** Permanently removes an administrator login when no domain records depend on it. */
@Service
@RequiredArgsConstructor
public class DeleteUserAccount {

    private final UserRepository userRepository;
    private final TokenIssuer tokenIssuer;
    private final UserEvents userEvents;

    @Transactional
    public void delete(Long id) {
        ValidationUtils.requireNonNull(id, "User ID");
        if (com.app.meridian.security.SecurityUtils.userId().equals(id)) {
            throw new BadRequestException("You cannot delete your own account");
        }
        var user = userRepository.findAdministratorByIdAcrossAllBranches(id)
                .orElseThrow(() -> new NotFoundException("Administrator not found"));
        if (user.getRole() != com.app.meridian.user.enums.Role.ADMIN
                && user.getRole() != com.app.meridian.user.enums.Role.SUPERADMIN) {
            throw new BadRequestException("Only administrator accounts can be deleted here");
        }
        try {
            userRepository.delete(user);
            userRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("This administrator account is linked to existing records. Deactivate it instead.");
        }
        tokenIssuer.revokeAllForUser(id);
        userEvents.broadcastDeleted(id);
    }
}
