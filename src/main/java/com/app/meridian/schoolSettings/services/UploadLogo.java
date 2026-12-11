package com.app.meridian.schoolSettings.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.media.enums.ImagePurpose;
import com.app.meridian.media.enums.UploadJobStatus;
import com.app.meridian.media.dto.ImageUploadResponseDTO;
import com.app.meridian.media.services.UploadImage;
import com.app.meridian.schoolSettings.SchoolSettings;

import lombok.RequiredArgsConstructor;

/**
 * The school logo, through the shared image pipeline: compressed, then stored in Cloudinary when it
 * is configured (local disk until then). Synchronous on purpose — the settings tab shows the new
 * logo as soon as the response lands.
 *
 * <p>Admin-only at the controller ({@code POST /api/meridian/settings/logo}); {@code UploadImage}
 * re-checks the role and writes the finished URL onto the settings row.
 */
@Service
@RequiredArgsConstructor
public class UploadLogo {

    private final UploadImage uploadImage;
    private final UpdateSchoolSettings updateSchoolSettings;

    @Transactional
    public SchoolSettings upload(MultipartFile file) {
        ImageUploadResponseDTO result = uploadImage.uploadNow(file, ImagePurpose.SCHOOL_LOGO, null);
        if (result.status() != UploadJobStatus.COMPLETED) {
            throw new BadRequestException(result.error() == null
                    ? "The logo could not be stored" : result.error());
        }
        return updateSchoolSettings.setLogo(result.url());
    }
}
