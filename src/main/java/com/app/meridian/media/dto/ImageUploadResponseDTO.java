package com.app.meridian.media.dto;

import com.app.meridian.media.enums.ImagePurpose;
import com.app.meridian.media.enums.UploadJobStatus;

import com.app.meridian.media.UploadJob;

/**
 * The answer to an upload. For the queued form only {@code jobId} and {@code status} are filled in;
 * poll {@code GET /api/meridian/uploads/images/{jobId}} until the status is {@code COMPLETED}.
 *
 * @param url the stored image — absolute on Cloudinary, {@code /uploads/…} on local disk
 */
public record ImageUploadResponseDTO(String jobId, UploadJobStatus status, ImagePurpose purpose,
        String url, String publicId, Integer width, Integer height, Long bytes, String format,
        String error) {

    public static ImageUploadResponseDTO of(UploadJob job) {
        return new ImageUploadResponseDTO(job.id(), job.status(), job.purpose(), job.url(),
                job.publicId(), job.width(), job.height(), job.bytes(), job.format(), job.error());
    }
}
