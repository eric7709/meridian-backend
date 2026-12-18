package com.app.meridian.announcement;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import com.app.meridian.announcement.enums.AnnouncementAudience;
import com.app.meridian.common.BaseEntity;
import com.app.meridian.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Getter
@Setter
@Entity
@jakarta.persistence.EntityListeners(com.app.meridian.branch.BranchStamp.class)
@org.hibernate.annotations.Filter(name = "branch", condition = "(:branchId = 0 or branch_id is null or branch_id = :branchId)")
@NoArgsConstructor
@Table(name = "announcements")
public class Announcement extends BaseEntity implements com.app.meridian.branch.BranchStamp.Owned {

    @jakarta.persistence.Column(name = "branch_id", updatable = false)
    private Long branchId;

    @Override
    public boolean branchRequired() { return false; }

    @Override
    public boolean takesCallerBranch() { return true; }

    /** Posted by the superadmin for every branch: it has no branch of its own. */
    public boolean isSchoolWide() { return branchId == null; }


    @NotNull
    @Column(name = "title", nullable = false)
    private String title;

    @NotNull
    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "audience", nullable = false)
    private AnnouncementAudience audience;

    @Column(name = "event_at", nullable = true)
    private LocalDateTime eventAt;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "createdBy_id", nullable = true, foreignKey = @ForeignKey(name = "fk_announcements_createdBy"))
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private User createdBy;

    /** Only used when audience is SPECIFIC. */
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "announcement_recipients",
            joinColumns = @JoinColumn(name = "announcement_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    private Set<User> recipients = new HashSet<>();

}
