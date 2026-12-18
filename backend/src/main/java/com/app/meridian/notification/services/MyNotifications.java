package com.app.meridian.notification.services;

import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.notification.Notification;
import com.app.meridian.notification.NotificationRepository;
import com.app.meridian.security.SecurityUtils;

import lombok.RequiredArgsConstructor;

/** A user's own notifications. Nothing here accepts a user id: it is always the signed-in caller. */
@Service
@RequiredArgsConstructor
public class MyNotifications {

    private final NotificationRepository notificationRepository;

    @Transactional(readOnly = true)
    public Page<Notification> list(boolean unreadOnly, int page, int limit) {
        var pageable = PageRequest.of(Math.max(page - 1, 0), Math.min(Math.max(limit, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        Long me = SecurityUtils.userId();
        return unreadOnly
                ? notificationRepository.findByRecipientIdAndReadAtIsNull(me, pageable)
                : notificationRepository.findByRecipientId(me, pageable);
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return notificationRepository.countByRecipientIdAndReadAtIsNull(SecurityUtils.userId());
    }

    @Transactional
    public Notification markRead(Long id) {
        Notification notification = notificationRepository.findByIdAndRecipientId(id, SecurityUtils.userId())
                .orElseThrow(() -> new NotFoundException("Notification not found"));
        if (notification.getReadAt() == null) {
            notification.setReadAt(LocalDateTime.now());
            notificationRepository.save(notification);
        }
        return notification;
    }

    @Transactional
    public int markAllRead() {
        var unread = notificationRepository.findByRecipientIdAndReadAtIsNull(SecurityUtils.userId());
        LocalDateTime now = LocalDateTime.now();
        unread.forEach(notification -> notification.setReadAt(now));
        notificationRepository.saveAll(unread);
        return unread.size();
    }
}
