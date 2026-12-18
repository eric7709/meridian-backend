package com.app.meridian.announcement.services;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.announcement.Announcement;
import com.app.meridian.announcement.AnnouncementRepository;
import com.app.meridian.announcement.dto.AnnouncementResponseDTO;
import com.app.meridian.announcement.enums.AnnouncementAudience;
import com.app.meridian.announcement.utils.AnnouncementMapper;
import com.app.meridian.user.enums.Role;

import lombok.RequiredArgsConstructor;

/** Role feed plus the announcements addressed to this person (named, or as a prefect / class captain). Admins also see every private one. */
@Service
@RequiredArgsConstructor
public class GetAnnouncementFeedForUser {

    private final GetAnnouncementFeed getAnnouncementFeed;
    private final AnnouncementRepository announcementRepository;
    private final AnnouncementMapper announcementMapper;
    private final StudentLeaders studentLeaders;

    @Transactional(readOnly = true)
    public List<AnnouncementResponseDTO> get(Long userId, Role role) {
        List<Announcement> specific = (role == Role.ADMIN || role == Role.IT_SUPPORT)
                ? announcementRepository.findByAudienceOrderByCreatedAtDesc(AnnouncementAudience.SPECIFIC)
                : announcementRepository.findSpecificForUser(AnnouncementAudience.SPECIFIC, userId);
        List<AnnouncementResponseDTO> merged = new ArrayList<>(getAnnouncementFeed.get(role));
        merged.addAll(announcementMapper.mapAllToResponse(specific));
        if (role == Role.STUDENT) {
            // Prefects and class captains also get the announcements meant for them.
            Set<AnnouncementAudience> leaderAudiences = studentLeaders.audiencesOf(userId);
            if (!leaderAudiences.isEmpty()) {
                merged.addAll(announcementMapper.mapAllToResponse(
                        announcementRepository.findByAudienceInOrderByCreatedAtDesc(List.copyOf(leaderAudiences))));
            }
        }
        merged.sort(Comparator.comparing(AnnouncementResponseDTO::getCreatedAt,
                Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder())));
        return merged;
    }
}
