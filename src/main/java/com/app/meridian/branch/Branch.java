package com.app.meridian.branch;

import com.app.meridian.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

@Getter @Setter @NoArgsConstructor
@Entity @Table(name = "branches")
@FilterDef(name = "branch", autoEnabled = true,
        parameters = {
        @ParamDef(name = "branchId", type = Long.class, resolver = BranchContext.class),
        @ParamDef(name = "selfId", type = Long.class, resolver = BranchContext.Self.class)})
public class Branch extends BaseEntity {
    @Column(nullable = false, unique = true)
    private String name;
}
