package com.app.meridian.announcement.services;

import com.app.meridian.announcement.Announcement;
import com.app.meridian.announcement.AnnouncementRepository;
import com.app.meridian.announcement.enums.AnnouncementAudience;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.security.SecurityUtils;
import com.app.meridian.user.enums.Role;
import com.app.meridian.utils.ValidationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetAnnouncementById {

    private final AnnouncementRepository announcementRepository;
    private final StudentLeaders studentLeaders;

    @Transactional(readOnly = true)
    public Announcement get(Long id) {
        ValidationUtils.requireNonNull(id, "Announcement ID");
        Announcement announcement = announcementRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Announcement not found"));
        if (!SecurityUtils.isAdmin() && !visibleToCaller(announcement)) {
            throw new NotFoundException("Announcement not found");
        }
        return announcement;
    }

    private boolean visibleToCaller(Announcement a) {
        AnnouncementAudience audience = a.getAudience();
        Role role = SecurityUtils.role();
        return audience == AnnouncementAudience.ALL
                || (audience == AnnouncementAudience.TEACHER && role == Role.TEACHER)
                || (audience == AnnouncementAudience.STUDENT && role == Role.STUDENT)
                || (role == Role.STUDENT && studentLeaders.audiencesOf(SecurityUtils.userId()).contains(audience))
                || (audience == AnnouncementAudience.SPECIFIC
                        && a.getRecipients().stream().anyMatch(u -> u.getId().equals(SecurityUtils.userId())));
    }
}
