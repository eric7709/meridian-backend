package com.app.meridian.announcement;

import java.util.List;
import com.app.meridian.announcement.enums.AnnouncementAudience;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long>, JpaSpecificationExecutor<Announcement> {

    List<Announcement> findByAudienceInOrderByCreatedAtDesc(List<AnnouncementAudience> audiences);

    List<Announcement> findByAudienceOrderByCreatedAtDesc(AnnouncementAudience audience);

    @Query("select distinct a from Announcement a join a.recipients r "
            + "where a.audience = :specific and r.id = :userId order by a.createdAt desc")
    List<Announcement> findSpecificForUser(@Param("specific") AnnouncementAudience specific,
            @Param("userId") Long userId);
}
