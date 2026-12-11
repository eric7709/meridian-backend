package com.app.meridian.media.enums;

public enum UploadJobStatus {
    /** Handed to the worker pool; compression and the upload are still running. */
    QUEUED,
    /** Done — {@code url} is usable. */
    COMPLETED,
    /** Compression or the upload failed; {@code error} says why. Uploading again is safe. */
    FAILED
}
