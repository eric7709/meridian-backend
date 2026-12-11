package com.app.meridian.media;

import com.app.meridian.media.enums.ImagePurpose;
import com.app.meridian.media.enums.UploadJobStatus;

import java.time.Instant;

/**
 * One picture's trip through the worker: what was asked for, and how it ended.
 *
 * @param userId  the account behind the photo (null for a logo or a one-off upload)
 * @param url     the finished URL — the only field the client usually needs
 * @param error   why it failed, when {@code status} is FAILED
 */
public record UploadJob(String id, UploadJobStatus status, ImagePurpose purpose, Long userId,
        String url, String publicId, Integer width, Integer height, Long bytes, String format,
        String error, Instant createdAt, Instant finishedAt) {

    public static UploadJob queued(String id, ImagePurpose purpose, Long userId) {
        return new UploadJob(id, UploadJobStatus.QUEUED, purpose, userId, null, null, null, null,
                null, null, null, Instant.now(), null);
    }

    public UploadJob completed(String url, String publicId, int width, int height, long size,
            String format) {
        return new UploadJob(id, UploadJobStatus.COMPLETED, purpose, userId, url, publicId, width,
                height, size, format, null, createdAt, Instant.now());
    }

    public UploadJob failed(String reason) {
        return new UploadJob(id, UploadJobStatus.FAILED, purpose, userId, null, null, null, null,
                null, null, reason, createdAt, Instant.now());
    }
}
