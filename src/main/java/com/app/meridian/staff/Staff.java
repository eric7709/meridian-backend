package com.app.meridian.staff;

import com.app.meridian.common.BaseEntity;
import com.app.meridian.department.Department;
import com.app.meridian.staff.enums.EmploymentType;
import com.app.meridian.staff.enums.StaffRole;
import com.app.meridian.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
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
@org.hibernate.annotations.Filter(name = "branch", condition = "(:branchId = 0 or user_id in (select u.id from users u where u.branch_id = :branchId or u.role = 'PRINCIPAL'))")
@NoArgsConstructor
@Table(name = "staff")
public class Staff extends BaseEntity {

    @Column(name = "staff_no", nullable = true, unique = true)
    private String staffNo;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "staff_role", nullable = false)
    private StaffRole staffRole;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", nullable = false)
    private EmploymentType employmentType;

    @Column(name = "phone", nullable = true)
    private String phone;

    @Column(name = "nationality", nullable = true)
    private String nationality;

    @Column(name = "state_of_origin", nullable = true)
    private String stateOfOrigin;

    @Column(name = "lga_of_origin", nullable = true)
    private String lgaOfOrigin;

    @Column(name = "religion", nullable = true)
    private String religion;

    @Column(name = "home_address", nullable = true, length = 1000)
    private String homeAddress;

    @Column(name = "place_of_birth", nullable = true)
    private String placeOfBirth;

    @Column(name = "hometown", nullable = true)
    private String hometown;

    @Column(name = "residential_state", nullable = true)
    private String residentialState;

    @Column(name = "residential_lga", nullable = true)
    private String residentialLga;

    @Column(name = "residential_city", nullable = true)
    private String residentialCity;

    @OneToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_staff_user"), unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @NotNull
    private User user;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "department_id", nullable = true, foreignKey = @ForeignKey(name = "fk_staff_department"))
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Department department;

}
