package com.app.meridian.media;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/**
 * In-memory status of the queued uploads. A job lives for an hour so a client can poll it, then it is
 * pruned — nothing here needs to survive a restart, because a completed upload has already written
 * its URL to the row that owns the picture.
 */
@Slf4j
@Component
public class UploadJobRegistry {

    private static final Duration TTL = Duration.ofHours(1);

    private final ConcurrentHashMap<String, UploadJob> jobs = new ConcurrentHashMap<>();

    public void put(UploadJob job) {
        prune();
        jobs.put(job.id(), job);
    }

    public Optional<UploadJob> find(String id) {
        return Optional.ofNullable(jobs.get(id));
    }

    public void replace(UploadJob job) {
        jobs.put(job.id(), job);
    }

    private void prune() {
        Instant cutoff = Instant.now().minus(TTL);
        jobs.entrySet().removeIf(entry -> entry.getValue().createdAt().isBefore(cutoff));
    }
}
