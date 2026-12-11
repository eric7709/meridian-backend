package com.app.meridian.media.services;

import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.ForbiddenException;
import com.app.meridian.media.enums.ImagePurpose;
import com.app.meridian.media.UploadJob;
import com.app.meridian.media.UploadJobRegistry;
import com.app.meridian.media.UploadProperties;
import com.app.meridian.media.dto.ImageUploadResponseDTO;
import com.app.meridian.media.storage.ImageStorage;
import com.app.meridian.media.storage.StoredImage;
import com.app.meridian.schoolSettings.services.UpdateSchoolSettings;
import com.app.meridian.user.User;
import com.app.meridian.user.enums.Role;
import com.app.meridian.user.services.GetCurrentUser;

import lombok.extern.slf4j.Slf4j;

/**
 * The entry point of the image pipeline: validate, hand to the worker, answer immediately.
 *
 * <p>Compressing and uploading a photo takes a few hundred milliseconds and a network round trip.
 * Nothing a form submit should wait for — so {@link #accept} queues the work on the media pool and
 * returns a job id, while {@link #uploadNow} exists for callers that really do need the URL in the
 * same response (the school logo, and every test).
 *
 * <p>Where the bytes end up is decided by {@code meridian.cloudinary.enabled}: Cloudinary when the
 * credentials are filled in, local disk otherwise. The caller never knows the difference — both
 * return a URL.
 */
@Slf4j
@Service
public class UploadImage {

    private static final Set<String> ACCEPTED_TYPES = Set.of("image/jpeg", "image/jpg", "image/png");

    private final ImageCompressor compressor;
    private final ImageStorage storage;
    private final UploadJobRegistry registry;
    private final UploadProperties properties;
    private final SetUserImage setUserImage;
    private final UpdateSchoolSettings updateSchoolSettings;
    private final GetCurrentUser getCurrentUser;
    private final ThreadPoolTaskExecutor executor;

    public UploadImage(ImageCompressor compressor, ImageStorage storage, UploadJobRegistry registry,
            UploadProperties properties, SetUserImage setUserImage,
            UpdateSchoolSettings updateSchoolSettings, GetCurrentUser getCurrentUser,
            @Qualifier("mediaExecutor") ThreadPoolTaskExecutor executor) {
        this.compressor = compressor;
        this.storage = storage;
        this.registry = registry;
        this.properties = properties;
        this.setUserImage = setUserImage;
        this.updateSchoolSettings = updateSchoolSettings;
        this.getCurrentUser = getCurrentUser;
        this.executor = executor;
    }

    /** Queues the picture and answers at once; the client polls the job, or never looks again. */
    public ImageUploadResponseDTO accept(MultipartFile file, ImagePurpose purpose, Long userId) {
        Long target = targetUserId(purpose, userId);
        byte[] raw = validated(file);
        String name = nameFor(purpose);
        UploadJob job = UploadJob.queued(UUID.randomUUID().toString(), purpose, target);
        registry.put(job);
        executor.execute(() -> process(job, raw, name));
        log.info("Queued {} upload as job {} ({} bytes)", purpose, job.id(), raw.length);
        return ImageUploadResponseDTO.of(job);
    }

    /** Same work, same result — just done before the response is written. */
    public ImageUploadResponseDTO uploadNow(MultipartFile file, ImagePurpose purpose, Long userId) {
        Long target = targetUserId(purpose, userId);
        byte[] raw = validated(file);
        UploadJob job = UploadJob.queued(UUID.randomUUID().toString(), purpose, target);
        registry.put(job);
        UploadJob done = process(job, raw, nameFor(purpose));
        return ImageUploadResponseDTO.of(done);
    }

    private UploadJob process(UploadJob job, byte[] raw, String name) {
        try {
            ImageCompressor.Compressed compressed = compressor.compress(raw);
            StoredImage stored = storage.store(compressed.bytes(), compressed.format(), name,
                    compressed.width(), compressed.height());
            applyToOwner(job, stored.url());
            UploadJob done = job.completed(stored.url(), stored.publicId(), stored.width(),
                    stored.height(), stored.bytes(), stored.format());
            registry.replace(done);
            log.info("Job {} finished: {} ({}x{}, {} bytes)", job.id(), stored.url(), stored.width(),
                    stored.height(), stored.bytes());
            return done;
        } catch (RuntimeException ex) {
            UploadJob failed = job.failed(ex.getMessage() == null ? "The upload failed" : ex.getMessage());
            registry.replace(failed);
            log.warn("Job {} failed: {}", job.id(), failed.error());
            return failed;
        }
    }

    /** Writes the finished URL where it belongs: a user row, the settings row, or nowhere. */
    private void applyToOwner(UploadJob job, String url) {
        if (job.userId() != null) {
            setUserImage.apply(job.userId(), url);
        } else if (job.purpose() == ImagePurpose.SCHOOL_LOGO) {
            updateSchoolSettings.setLogo(url);
        }
    }

    /**
     * Who the picture belongs to, and whether this caller may touch it.
     *
     * <p>{@code USER_AVATAR} always means the signed-in account, whatever {@code userId} says. A
     * student's or staff member's photo needs an admin (or IT support) and an explicit id.
     */
    private Long targetUserId(ImagePurpose purpose, Long requestedUserId) {
        User actor = getCurrentUser.get();
        return switch (purpose == null ? ImagePurpose.OTHER : purpose) {
            case USER_AVATAR -> actor.getId();
            case STUDENT_PHOTO, STAFF_PHOTO -> {
                requireAdmin(actor, "Only an admin can change another account's photo");
                if (requestedUserId == null) {
                    throw new BadRequestException("Send the userId whose photo this is");
                }
                yield requestedUserId;
            }
            case SCHOOL_LOGO -> {
                requireAdmin(actor, "Only an admin can change the school logo");
                yield null;
            }
            case OTHER -> null;
        };
    }

    private void requireAdmin(User actor, String message) {
        if (actor.getRole() != Role.ADMIN && actor.getRole() != Role.IT_SUPPORT) {
            throw new ForbiddenException(message);
        }
    }

    private byte[] validated(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Choose an image file");
        }
        long max = properties.maxBytes().toBytes();
        if (file.getSize() > max) {
            throw new BadRequestException("The image must be "
                    + Math.round(max / (1024.0 * 1024.0)) + "MB or smaller");
        }
        String contentType = file.getContentType() == null
                ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!contentType.isEmpty() && !ACCEPTED_TYPES.contains(contentType)) {
            throw new BadRequestException("Send a JPG or PNG image");
        }
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("The upload could not be read");
        }
    }

    private String nameFor(ImagePurpose purpose) {
        String prefix = switch (purpose == null ? ImagePurpose.OTHER : purpose) {
            case STUDENT_PHOTO -> "student-photo";
            case STAFF_PHOTO -> "staff-photo";
            case USER_AVATAR -> "avatar";
            case SCHOOL_LOGO -> "logo";
            case OTHER -> "image";
        };
        return prefix + "-" + UUID.randomUUID();
    }
}
