package com.app.meridian.announcement;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.app.meridian.announcement.dto.AnnouncementResponseDTO;
import com.app.meridian.announcement.services.GetAnnouncementFeedForUser;
import com.app.meridian.security.SecurityUtils;

import lombok.RequiredArgsConstructor;

/** Role-filtered announcements for the dashboards. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/meridian/announcements")
public class AnnouncementFeedController {

    private final GetAnnouncementFeedForUser getAnnouncementFeed;

    @GetMapping("/feed")
    public List<AnnouncementResponseDTO> feed() {
        return getAnnouncementFeed.get(SecurityUtils.userId(), SecurityUtils.role());
    }
}
