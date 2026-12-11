package com.app.meridian.notification;

import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.app.meridian.common.PageResponse;
import com.app.meridian.notification.dto.NotificationResponseDTO;
import com.app.meridian.notification.services.MyNotifications;
import com.app.meridian.notification.services.Notifier;

import lombok.RequiredArgsConstructor;

/** Every signed-in user reads and clears only their own notifications. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/meridian/notifications")
public class NotificationController {

    private final MyNotifications myNotifications;

    @GetMapping
    public PageResponse<NotificationResponseDTO> list(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int limit) {
        Page<Notification> result = myNotifications.list(unreadOnly, page, limit);
        return PageResponse.of(result, Notifier::toResponse);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount() {
        return Map.of("count", myNotifications.unreadCount());
    }

    @PostMapping("/{id}/read")
    public NotificationResponseDTO read(@PathVariable Long id) {
        return Notifier.toResponse(myNotifications.markRead(id));
    }

    @PostMapping("/read-all")
    public Map<String, Integer> readAll() {
        return Map.of("updated", myNotifications.markAllRead());
    }
}
