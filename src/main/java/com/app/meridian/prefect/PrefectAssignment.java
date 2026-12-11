package com.app.meridian.prefect;

import com.app.meridian.branch.BranchStamp;
import com.app.meridian.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** Who holds a school-wide post in one branch. */
@Getter @Setter @NoArgsConstructor
@Entity @Table(name = "prefect_assignments",
        uniqueConstraints = @UniqueConstraint(columnNames = {"post_id", "branch_id"}))
@EntityListeners(BranchStamp.class)
@org.hibernate.annotations.Filter(name = "branch", condition = "(:branchId = 0 or branch_id = :branchId)")
public class PrefectAssignment extends BaseEntity implements BranchStamp.Owned {

    @ManyToOne(optional = false)
    @JoinColumn(name = "post_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private PrefectPost post;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "branch_id", updatable = false)
    private Long branchId;
}
