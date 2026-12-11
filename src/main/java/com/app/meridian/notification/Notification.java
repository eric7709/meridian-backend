package com.app.meridian.notification;

import java.time.LocalDateTime;
import com.app.meridian.common.BaseEntity;
import com.app.meridian.notification.enums.NotificationType;
import com.app.meridian.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** Something worth telling one user about, e.g. "a student was enrolled in your class". */
@Getter
@Setter
@Entity
@NoArgsConstructor
@Table(name = "notifications")
public class Notification extends BaseEntity {

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private NotificationType type;

    @NotNull
    @Column(name = "title", nullable = false)
    private String title;

    @NotNull
    @Column(name = "message", nullable = false, length = 1000)
    private String message;

    /** Frontend route to open when the notification is clicked; optional. */
    @Column(name = "link_url", nullable = true)
    private String linkUrl;

    /** Null while unread. */
    @Column(name = "read_at", nullable = true)
    private LocalDateTime readAt;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false, foreignKey = @ForeignKey(name = "fk_notifications_recipient"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User recipient;
}
