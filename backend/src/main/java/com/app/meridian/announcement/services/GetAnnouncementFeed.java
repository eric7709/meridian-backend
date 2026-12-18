package com.app.meridian.announcement.services;

import java.util.List;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.announcement.AnnouncementRepository;
import com.app.meridian.announcement.dto.AnnouncementResponseDTO;
import com.app.meridian.announcement.enums.AnnouncementAudience;
import com.app.meridian.announcement.utils.AnnouncementMapper;
import com.app.meridian.cache.CacheNames;
import com.app.meridian.user.enums.Role;

import lombok.RequiredArgsConstructor;

/**
 * The role-wide part of the feed (cached): students see ALL + STUDENT, teachers ALL + TEACHER, admins
 * every group announcement. Prefect / class captain announcements depend on the person, so they are
 * added per user by {@link GetAnnouncementFeedForUser}. Announcements addressed to specific people are per user and are added by
 * {@link GetAnnouncementFeedForUser}, so nothing person-specific lands in this cache.
 */
@Service
@RequiredArgsConstructor
public class GetAnnouncementFeed {

    private final AnnouncementRepository announcementRepository;
    private final AnnouncementMapper announcementMapper;

    @Cacheable(cacheNames = CacheNames.ANNOUNCEMENT_FEED, key = "#role", condition = "T(com.app.meridian.branch.BranchContext).current() == 0")
    @Transactional(readOnly = true)
    public List<AnnouncementResponseDTO> get(Role role) {
        List<AnnouncementAudience> audiences;
        if (role == Role.ADMIN || role == Role.IT_SUPPORT) {
            audiences = List.of(AnnouncementAudience.ALL, AnnouncementAudience.STUDENT, AnnouncementAudience.TEACHER,
                    AnnouncementAudience.PREFECTS, AnnouncementAudience.CLASS_CAPTAINS, AnnouncementAudience.STUDENT_LEADERS);
        } else if (role == Role.TEACHER) {
            audiences = List.of(AnnouncementAudience.ALL, AnnouncementAudience.TEACHER);
        } else {
            audiences = List.of(AnnouncementAudience.ALL, AnnouncementAudience.STUDENT);
        }
        return announcementMapper.mapAllToResponse(
                announcementRepository.findByAudienceInOrderByCreatedAtDesc(audiences));
    }
}
