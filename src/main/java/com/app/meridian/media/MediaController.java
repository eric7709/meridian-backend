package com.app.meridian.media;

import com.app.meridian.media.enums.ImagePurpose;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.media.dto.ImageUploadResponseDTO;
import com.app.meridian.media.services.UploadImage;

import lombok.RequiredArgsConstructor;

/**
 * Image uploads, handled here instead of in a Next.js route: the API compresses, signs and stores,
 * so the Cloudinary secret never reaches the browser and every screen gets one URL shape.
 *
 * <p>{@code POST /images} answers {@code 202} with a job id and finishes the work on the media
 * worker pool — poll {@code GET /images/{jobId}} for the URL. {@code POST /images/sync} does the same
 * work before answering, which is what a settings form wants.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/meridian/uploads")
public class MediaController {

    private final UploadImage uploadImage;
    private final UploadJobRegistry registry;

    /** Queue an image. Purpose decides where the URL lands; see {@link ImagePurpose}. */
    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ImageUploadResponseDTO upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "USER_AVATAR") ImagePurpose purpose,
            @RequestParam(required = false) Long userId) {
        return uploadImage.accept(file, purpose, userId);
    }

    /** Same as above, but the response already carries the URL. */
    @PostMapping(value = "/images/sync", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ImageUploadResponseDTO uploadNow(
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "USER_AVATAR") ImagePurpose purpose,
            @RequestParam(required = false) Long userId) {
        return uploadImage.uploadNow(file, purpose, userId);
    }

    /** Poll a queued upload: QUEUED, then COMPLETED with the URL (or FAILED with a reason). */
    @GetMapping("/images/{jobId}")
    public ImageUploadResponseDTO job(@PathVariable String jobId) {
        return registry.find(jobId)
                .map(ImageUploadResponseDTO::of)
                .orElseThrow(() -> new NotFoundException("That upload job is unknown or has expired"));
    }
}
