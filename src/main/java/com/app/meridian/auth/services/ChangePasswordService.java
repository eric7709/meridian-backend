package com.app.meridian.auth.services;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.auth.dto.ChangePasswordRequestDTO;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.user.User;
import com.app.meridian.user.UserRepository;
import com.app.meridian.user.services.GetCurrentUser;
import com.app.meridian.user.utils.PasswordPolicy;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChangePasswordService {
    private final GetCurrentUser getCurrentUser;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void change(ChangePasswordRequestDTO request) {
        if (request == null) throw new BadRequestException("Current password and new password are required");
        ValidationUtils.requireNonBlank(request.currentPassword(), "Current password");
        PasswordPolicy.validate(request.newPassword());
        User user = getCurrentUser.get();
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Your current password is incorrect");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Your new password must be different from your current password");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }
}
