package com.app.meridian.announcement.dto;

import java.time.LocalDateTime;
import java.util.List;
import com.app.meridian.announcement.enums.AnnouncementAudience;
/** Payload accepted by create and update. Update only applies non-null fields.
 * audience SPECIFIC needs recipientIds; any other audience clears the recipients. */
public record AnnouncementRequestDTO(String title, String content, AnnouncementAudience audience, LocalDateTime eventAt, Long createdById, List<Long> recipientIds) {
}
