package com.app.meridian.notification.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.notification.Notification;
import com.app.meridian.realtime.RealtimeHub;
import com.app.meridian.notification.NotificationRepository;
import com.app.meridian.notification.dto.NotificationResponseDTO;
import com.app.meridian.notification.enums.NotificationType;
import com.app.meridian.user.User;

import lombok.RequiredArgsConstructor;

/**
 * The one way the rest of the app tells a user something. Joins the caller's transaction, so a
 * notification only exists if the thing it announces really happened.
 */
@Service
@RequiredArgsConstructor
public class Notifier {

    private final NotificationRepository notificationRepository;
    private final RealtimeHub realtimeHub;

    /** A null recipient is ignored: "the form teacher" may simply not be set yet. */
    @Transactional
    public Notification send(User recipient, NotificationType type, String title, String message, String linkUrl) {
        if (recipient == null) {
            return null;
        }
        Notification notification = new Notification();
        notification.setRecipient(recipient);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message.length() > 1000 ? message.substring(0, 997) + "..." : message);
        notification.setLinkUrl(linkUrl);
        Notification saved = notificationRepository.save(notification);
        realtimeHub.sendToUser(recipient.getId(), "notification", toResponse(saved));
        return saved;
    }

    public static NotificationResponseDTO toResponse(Notification n) {
        return new NotificationResponseDTO(n.getId(), n.getType().name(), n.getTitle(), n.getMessage(),
                n.getLinkUrl(), n.getReadAt() != null, n.getCreatedAt());
    }
}
