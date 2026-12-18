package com.app.meridian.announcement.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import com.app.meridian.announcement.enums.AnnouncementAudience;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class AnnouncementResponseDTO {

    private Long id;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String title;
    private String content;
    private AnnouncementAudience audience;
    private LocalDateTime eventAt;
    private Long createdById;
    private String createdByName;
    /** True for an announcement that belongs to every branch; only a superadmin may change it. */
    private boolean schoolWide;
    /** Filled only when audience is SPECIFIC. */
    private List<AnnouncementRecipientDTO> recipients = new ArrayList<>();
}
