package com.app.meridian.prefect;

import com.app.meridian.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Getter @Setter @NoArgsConstructor
@Entity @Table(name = "prefect_posts",
        uniqueConstraints = @UniqueConstraint(columnNames = {"section", "title"}))
public class PrefectPost extends BaseEntity {
    public enum Section { JUNIOR, SENIOR }

    @Column(name = "title", nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "section", nullable = false)
    private Section section;
}
