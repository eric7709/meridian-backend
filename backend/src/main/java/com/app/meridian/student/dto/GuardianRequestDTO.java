package com.app.meridian.student.dto;

import com.app.meridian.student.enums.GuardianTitle;

/** One parent or guardian on the registration form. Title, name and phone are required. */
public record GuardianRequestDTO(GuardianTitle title, String fullName, String phone, String email, String occupation, String address) {
}
