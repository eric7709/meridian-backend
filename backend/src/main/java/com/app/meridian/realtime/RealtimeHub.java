package com.app.meridian.realtime;

import java.io.IOException;
import java.util.Collection;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.app.meridian.user.enums.Role;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;

/**
 * Server-sent events to signed-in users: one long-lived stream per browser tab.
 *
 * <p>Unlike the open STOMP topics, a stream belongs to an authenticated user, so an event can be
 * addressed to one person ("your payment went through"), to the admins of one branch or to everyone.
 * Branch data must never go through {@link #sendToAll}: only things that are the same for every branch
 * (such as the term, which is school-wide). Sends made
 * inside a transaction are held back until it commits, so nobody is told about something that was
 * rolled back. A heartbeat every 25 seconds keeps proxies from closing idle streams and lets us drop
 * dead connections.
 *
 * <p>Streams live in this server's memory: with several backend instances, an event reaches only the
 * users connected to the instance that produced it.
 */
@Slf4j
@Component
public class RealtimeHub {

    /** {@code branchId}: 0 sees every branch (superadmin), -1 has none, otherwise the user's own branch. */
    private record Subscriber(Long userId, Role role, long branchId, SseEmitter emitter) {
    }

    private final Set<Subscriber> subscribers = ConcurrentHashMap.newKeySet();
    private final ScheduledExecutorService heartbeat = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "sse-heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    @PostConstruct
    void startHeartbeat() {
        heartbeat.scheduleAtFixedRate(this::ping, 25, 25, TimeUnit.SECONDS);
    }

    @PreDestroy
    void stop() {
        heartbeat.shutdownNow();
        subscribers.forEach(s -> s.emitter().complete());
        subscribers.clear();
    }

    /** Opens a stream for this user. The browser reconnects by itself if it drops. */
    public SseEmitter subscribe(Long userId, Role role, long branchId) {
        SseEmitter emitter = new SseEmitter(0L); // no server-side timeout; the heartbeat finds dead ones
        Subscriber subscriber = new Subscriber(userId, role, branchId, emitter);
        subscribers.add(subscriber);
        emitter.onCompletion(() -> subscribers.remove(subscriber));
        emitter.onTimeout(() -> subscribers.remove(subscriber));
        emitter.onError(error -> subscribers.remove(subscriber));
        deliver(subscriber, "ready", "ok");
        return emitter;
    }

    public void sendToUser(Long userId, String event, Object data) {
        send(s -> s.userId().equals(userId), event, data);
    }

    /** Users with this role in the given branch, plus unrestricted (superadmin) streams. */
    public void sendToRole(Role role, Long branchId, String event, Object data) {
        send(s -> reachesRole(s.role(), s.branchId(), role, branchId), event, data);
    }

    static boolean reachesRole(Role subscriberRole, long subscriberBranch, Role role, Long eventBranch) {
        return subscriberRole == role
                && (subscriberBranch == 0 || (eventBranch != null && subscriberBranch == eventBranch));
    }

    /**
     * Users holding any of these roles in the given branch, plus unrestricted (superadmin) streams.
     * A {@code null} branch means a school-wide event: every branch is reached.
     */
    public void sendToRoles(Collection<Role> roles, Long branchId, String event, Object data) {
        send(s -> reachesRoles(s.role(), s.branchId(), roles, branchId), event, data);
    }

    static boolean reachesRoles(Role subscriberRole, long subscriberBranch, Collection<Role> roles, Long eventBranch) {
        return roles.contains(subscriberRole)
                && (eventBranch == null || subscriberBranch == 0 || subscriberBranch == eventBranch);
    }

    /** For events that carry nothing branch-specific. Never use it for a branch's own records. */
    public void sendToAll(String event, Object data) {
        send(s -> true, event, data);
    }

    private void send(Predicate<Subscriber> target, String event, Object data) {
        Runnable task = () -> subscribers.stream().filter(target).forEach(s -> deliver(s, event, data));
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

    private void deliver(Subscriber subscriber, String event, Object data) {
        try {
            subscriber.emitter().send(SseEmitter.event().name(event).data(data, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            subscribers.remove(subscriber); // the browser went away
        }
    }

    private void ping() {
        for (Subscriber subscriber : subscribers) {
            try {
                subscriber.emitter().send(SseEmitter.event().comment("ping"));
            } catch (IOException | IllegalStateException e) {
                subscribers.remove(subscriber);
            }
        }
    }
}
