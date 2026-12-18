package com.app.meridian.media.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.user.User;
import com.app.meridian.user.UserEvents;
import com.app.meridian.user.utils.UserMapper;
import com.app.meridian.user.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Writes a finished picture's URL onto the account, so a student, a teacher and an admin all get
 * their photo from the same column and every screen reads it from the response DTO.
 */
@Service
@RequiredArgsConstructor
public class SetUserImage {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final UserEvents userEvents;

    @Transactional
    public String apply(Long userId, String imageUrl) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BadRequestException("That account does not exist"));
        user.setImageUrl(imageUrl);
        User saved = userRepository.save(user);
        userEvents.broadcastUpdated(userMapper.toResponse(saved));
        return saved.getImageUrl();
    }
}
