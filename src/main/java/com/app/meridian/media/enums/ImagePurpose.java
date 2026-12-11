package com.app.meridian.media.enums;

/**
 * What the picture is for. The purpose decides who may upload it and, when it is not
 * {@link #OTHER}, which row the finished URL is written to.
 */
public enum ImagePurpose {
    /** A student's photo — written to {@code users.image_url} of the linked account. */
    STUDENT_PHOTO,
    /** A teacher's or other staff member's photo — same row, different screen. */
    STAFF_PHOTO,
    /** The signed-in user's own avatar — any role. */
    USER_AVATAR,
    /** The school logo — written to {@code school_settings.logo_url}. */
    SCHOOL_LOGO,
    /** Anything else: the URL is returned to the caller and nothing is saved. */
    OTHER
}
