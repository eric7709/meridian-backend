package com.app.meridian.media.services;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * The worker pool that does compression and the Cloudinary round trip, so a photo upload never holds
 * a request thread. It is deliberately small (2..4 threads, 64 queued): an image flow that overflows
 * is a bug worth seeing, not something to hide behind an unbounded queue. When the queue is full the
 * caller runs the job itself — slow for that one request, but the picture is never dropped.
 */
@Configuration
public class MediaWorkerConfig {

    @Bean("mediaExecutor")
    public ThreadPoolTaskExecutor mediaExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(64);
        executor.setThreadNamePrefix("media-");
        executor.setRejectedExecutionHandler(
                new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(20);
        executor.initialize();
        return executor;
    }
}
