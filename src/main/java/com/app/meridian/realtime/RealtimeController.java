package com.app.meridian.realtime;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.app.meridian.security.SecurityUtils;

import lombok.RequiredArgsConstructor;

/** The signed-in user's live event stream. Authenticated like every other endpoint. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/meridian/realtime")
public class RealtimeController {

    private final RealtimeHub hub;

    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("X-Accel-Buffering", "no") // nginx: do not hold the stream back
                .body(hub.subscribe(SecurityUtils.userId(), SecurityUtils.role(), SecurityUtils.principal().branchId()));
    }
}
