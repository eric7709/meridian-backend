package com.app.meridian.notification.dto;

import java.time.LocalDateTime;

public record NotificationResponseDTO(
        Long id,
        String type,
        String title,
        String message,
        String linkUrl,
        boolean read,
        LocalDateTime createdAt) {
}
