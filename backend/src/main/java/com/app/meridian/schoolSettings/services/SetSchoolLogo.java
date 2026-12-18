package com.app.meridian.schoolSettings.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.media.ImageUrlPolicy;
import com.app.meridian.schoolSettings.SchoolSettings;

import lombok.RequiredArgsConstructor;

/** Saves the school logo from a link the frontend already uploaded; a blank link removes the logo. */
@Service
@RequiredArgsConstructor
public class SetSchoolLogo {

    private final UpdateSchoolSettings updateSchoolSettings;
    private final ImageUrlPolicy imageUrlPolicy;

    @Transactional
    public SchoolSettings set(String imageUrl) {
        return updateSchoolSettings.setLogo(imageUrlPolicy.clean(imageUrl));
    }
}
