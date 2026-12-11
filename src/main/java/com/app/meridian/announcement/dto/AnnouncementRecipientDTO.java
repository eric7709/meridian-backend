package com.app.meridian.announcement.dto;

import com.app.meridian.user.enums.Role;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A person an announcement is addressed to. */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class AnnouncementRecipientDTO {

    private Long id;
    private String fullName;
    private Role role;
}
