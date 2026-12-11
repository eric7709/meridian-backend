package com.app.meridian.announcement.services;

import com.app.meridian.announcement.Announcement;
import com.app.meridian.announcement.AnnouncementEvents;
import com.app.meridian.announcement.AnnouncementRepository;
import com.app.meridian.announcement.dto.AnnouncementRequestDTO;
import com.app.meridian.announcement.enums.AnnouncementAudience;
import com.app.meridian.announcement.utils.AnnouncementMapper;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.user.User;
import com.app.meridian.user.services.GetCurrentUser;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CreateAnnouncement {

    private final EntityResolver entityResolver;
    private final AnnouncementRepository announcementRepository;
    private final AnnouncementEvents announcementEvents;
    private final AnnouncementMapper announcementMapper;
    private final GetCurrentUser getCurrentUser;

    @Transactional
    @CacheEvict(cacheNames = {"announcementFeed"}, allEntries = true)
    public Announcement create(AnnouncementRequestDTO request) {
        ValidationUtils.requireNonNull(request, "Request body");
        ValidationUtils.requireNonBlank(request.title(), "title");
        ValidationUtils.requireNonBlank(request.content(), "content");

        // Default the author to whoever is posting, so the form does not need to send an id.
        User createdBy = request.createdById() != null
                ? entityResolver.resolveUser(request.createdById())
                : getCurrentUser.get();

        Announcement entity = new Announcement();
        entity.setTitle(request.title().trim());
        entity.setContent(request.content().trim());
        AnnouncementAudience audience = request.audience() == null ? AnnouncementAudience.ALL : request.audience();
        List<Long> recipientIds = request.recipientIds();
        if (recipientIds != null && !recipientIds.isEmpty()) {
            audience = AnnouncementAudience.SPECIFIC;
        }
        if (audience == AnnouncementAudience.SPECIFIC) {
            if (recipientIds == null || recipientIds.isEmpty()) {
                throw new BadRequestException("Pick at least one person to send this announcement to");
            }
            Set<User> recipients = new LinkedHashSet<>();
            new LinkedHashSet<>(recipientIds).forEach(id -> recipients.add(entityResolver.resolveUser(id)));
            entity.setRecipients(recipients);
        }
        entity.setAudience(audience);
        if (request.eventAt() != null) {
            entity.setEventAt(request.eventAt());
        }
        entity.setCreatedBy(createdBy);

        Announcement saved = announcementRepository.save(entity);
        announcementEvents.broadcastCreated(announcementMapper.toResponse(saved));
        return saved;
    }
}
