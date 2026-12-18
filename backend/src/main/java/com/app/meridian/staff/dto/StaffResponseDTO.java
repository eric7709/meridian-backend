package com.app.meridian.staff.dto;

import java.time.LocalDateTime;
import com.app.meridian.staff.enums.EmploymentType;
import com.app.meridian.staff.enums.StaffRole;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class StaffResponseDTO {

    private Long id;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String staffNo;
    private StaffRole staffRole;
    private EmploymentType employmentType;
    private String phone;
    private String nationality;
    private String stateOfOrigin;
    private String lgaOfOrigin;
    private String religion;
    private String homeAddress;
    private String placeOfBirth;
    private String hometown;
    private String residentialState;
    private String residentialLga;
    private String residentialCity;
    private Long userId;
    private String userFullName;
    private Long departmentId;
    private String departmentName;
    private String userEmail;
    /** Whether the linked login account is active; false means the staff member is deactivated. */
    private Boolean userActive;
    private String imageUrl;
    private Long branchId;
    private String branchName;
}
