package com.app.meridian.announcement;

import java.util.EnumSet;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.app.meridian.announcement.enums.AnnouncementAudience;
import com.app.meridian.announcement.services.StudentLeaders;
import com.app.meridian.realtime.RealtimeHub;
import com.app.meridian.user.User;
import com.app.meridian.user.enums.Role;

import lombok.RequiredArgsConstructor;

/**
 * Tells connected browsers that an announcement was created, changed or removed, over the signed-in
 * server-sent-event stream. Only the people who may see the announcement are told: its audience, within
 * its own branch (or every branch for a school-wide one). Admins always hear about every announcement of
 * their branch, private ones included, because their management list shows them all.
 *
 * <p>The event carries a title for the pop-up but never the body; screens refetch the real data, and that
 * request applies the normal visibility rules again.
 */
@Component
@RequiredArgsConstructor
public class AnnouncementEvents {

    /** What the browser receives as the {@code announcement} event. */
    public record AnnouncementEvent(String action, Long id, String title, AnnouncementAudience audience, Long createdById) {
    }

    private static final Set<Role> MANAGERS = EnumSet.of(Role.ADMIN, Role.IT_SUPPORT, Role.SUPERADMIN);

    private final RealtimeHub realtimeHub;
    private final StudentLeaders studentLeaders;

    public void broadcastCreated(Announcement announcement) {
        publish("created", announcement, true);
    }

    public void broadcastUpdated(Announcement announcement) {
        publish("updated", announcement, true);
    }

    /** Call before the row is deleted, while its audience and recipients can still be read. */
    public void broadcastDeleted(Announcement announcement) {
        publish("deleted", announcement, false);
    }

    private void publish(String action, Announcement announcement, boolean withTitle) {
        if (announcement == null || announcement.getId() == null) {
            return;
        }
        User author = announcement.getCreatedBy();
        AnnouncementEvent event = new AnnouncementEvent(
                action,
                announcement.getId(),
                withTitle ? announcement.getTitle() : null,
                announcement.getAudience(),
                author == null ? null : author.getId());
        Long branchId = announcement.getBranchId();

        Set<Role> roles = EnumSet.copyOf(MANAGERS);
        switch (announcement.getAudience()) {
            case ALL -> roles = EnumSet.allOf(Role.class);
            case STUDENT -> roles.add(Role.STUDENT);
            case TEACHER -> roles.addAll(EnumSet.of(Role.TEACHER, Role.PRINCIPAL));
            case SPECIFIC -> announcement.getRecipients()
                    .forEach(recipient -> realtimeHub.sendToUser(recipient.getId(), "announcement", event));
            // Not every student: only the prefects / class captains it is meant for.
            case PREFECTS, CLASS_CAPTAINS, STUDENT_LEADERS -> studentLeaders.userIds(announcement.getAudience(), branchId)
                    .forEach(userId -> realtimeHub.sendToUser(userId, "announcement", event));
        }
        realtimeHub.sendToRoles(roles, branchId, "announcement", event);
    }
}
