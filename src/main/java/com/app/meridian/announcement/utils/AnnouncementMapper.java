package com.app.meridian.announcement.utils;

import java.util.List;
import com.app.meridian.announcement.Announcement;
import com.app.meridian.announcement.dto.AnnouncementRecipientDTO;
import com.app.meridian.announcement.dto.AnnouncementResponseDTO;
import com.app.meridian.user.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface AnnouncementMapper {

    @Mapping(target = "createdById", source = "createdBy.id")
    @Mapping(target = "createdByName", source = "createdBy.fullName")
    AnnouncementResponseDTO toResponse(Announcement entity);

    AnnouncementRecipientDTO toRecipient(User user);

    List<AnnouncementResponseDTO> mapAllToResponse(List<Announcement> entities);
}
