package com.app.meridian.user;

import jakarta.persistence.EntityListeners;
import java.time.LocalDateTime;
import com.app.meridian.common.BaseEntity;
import com.app.meridian.user.enums.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Entity
@EntityListeners(com.app.meridian.branch.BranchStamp.class)
@org.hibernate.annotations.Filter(name = "branch", condition = "(:branchId = 0 or branch_id = :branchId or id = :selfId)")
@NoArgsConstructor
@Table(name = "users")
public class User extends BaseEntity implements com.app.meridian.branch.BranchStamp.Owned {

    @Column(name = "branch_id", updatable = false)
    private Long branchId;

    /** Read-only view of the branch row, so responses can show its name. */
    @jakarta.persistence.ManyToOne(fetch = jakarta.persistence.FetchType.EAGER)
    @jakarta.persistence.JoinColumn(name = "branch_id", insertable = false, updatable = false)
    private com.app.meridian.branch.Branch branch;

    @Override
    public boolean branchRequired() { return role != Role.SUPERADMIN && role != Role.PRINCIPAL; }

    /** A superadmin may explicitly assign an account to a branch other than the active one. */
    @Override
    public boolean takesCallerBranch() {
        var authentication = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        return authentication == null || authentication.getAuthorities().stream()
                .noneMatch(authority -> "ROLE_SUPERADMIN".equals(authority.getAuthority()));
    }


    @NotNull
    @Column(name = "identifier", nullable = false, unique = true)
    private String identifier;

    @NotNull
    @Column(name = "email", nullable = false, unique = true)
    private String email;

    @NotNull
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @NotNull
    @Column(name = "full_name", nullable = false)
    private String fullName;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private Role role;

    @NotNull
    @Column(name = "active", nullable = false)
    private Boolean active;

    @Column(name = "last_login_at", nullable = true)
    private LocalDateTime lastLoginAt;

    /** Photo or avatar URL — Cloudinary when it is configured, /uploads/… otherwise. */
    @Column(name = "image_url", nullable = true, length = 512)
    private String imageUrl;

}
