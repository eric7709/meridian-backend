package com.app.meridian.student.dto;

import com.app.meridian.student.enums.GuardianTitle;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class GuardianResponseDTO {

    private Long id;
    private GuardianTitle title;
    private String fullName;
    private String phone;
    private String email;
    private String occupation;
    private String address;
}
