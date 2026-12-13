package com.app.meridian.classroom;

import jakarta.persistence.EntityListeners;
import com.app.meridian.classroom.enums.Level;
import com.app.meridian.common.BaseEntity;
import com.app.meridian.staff.Staff;
import com.app.meridian.department.Department;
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

@Getter
@Setter
@Entity
@EntityListeners(com.app.meridian.branch.BranchStamp.class)
@org.hibernate.annotations.Filter(name = "branch", condition = "(:branchId = 0 or branch_id = :branchId)")
@NoArgsConstructor
@Table(name = "classrooms")
public class ClassRoom extends BaseEntity implements com.app.meridian.branch.BranchStamp.Owned {

    @Column(name = "branch_id", updatable = false)
    private Long branchId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "branch_id", insertable = false, updatable = false)
    private com.app.meridian.branch.Branch branch;

    @lombok.Getter @lombok.Setter
    @Column(name = "captain_id")
    private Long captainId;

    @lombok.Getter @lombok.Setter
    @Column(name = "assistant_captain_id")
    private Long assistantCaptainId;


    @NotNull
    @Column(name = "name", nullable = false, unique = true)
    private String name;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "level", nullable = false)
    private Level level;

    @Column(name = "arm", nullable = true)
    private String arm;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "department_id", nullable = true, foreignKey = @ForeignKey(name = "fk_classrooms_department"))
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Department department;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "formTeacher_id", nullable = true, foreignKey = @ForeignKey(name = "fk_classrooms_formTeacher"))
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Staff formTeacher;

}
