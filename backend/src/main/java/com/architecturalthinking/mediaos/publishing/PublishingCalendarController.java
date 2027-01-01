package com.architecturalthinking.mediaos.publishing;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/publishing")
public class PublishingCalendarController {
    private final PublishingCalendarService calendar;
    public PublishingCalendarController(PublishingCalendarService calendar) { this.calendar = calendar; }

    @GetMapping("/calendar")
    public ResponseEntity<PublishingCalendarService.View> view() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(calendar.view());
    }
    @PostMapping("/posts")
    public PublishingCalendarService.View schedule(@RequestBody PublishingCalendarService.Schedule request, HttpServletRequest http) {
        return calendar.schedule(request, audit(http));
    }
    @PostMapping("/posts/{postId}/move")
    public PublishingCalendarService.View move(@PathVariable UUID postId, @RequestBody PublishingCalendarService.Move request, HttpServletRequest http) {
        audit(http); return calendar.move(postId, request);
    }
    @PostMapping("/posts/{postId}/cancel")
    public PublishingCalendarService.View cancel(@PathVariable UUID postId, HttpServletRequest http) {
        audit(http); return calendar.cancel(postId);
    }
    @PostMapping("/posts/{postId}/resolve")
    public PublishingCalendarService.View resolve(@PathVariable UUID postId, @RequestBody PublishingCalendarService.Resolve request, HttpServletRequest http) {
        audit(http); return calendar.resolve(postId, request);
    }
    @PostMapping("/pause")
    public PublishingCalendarService.View pause(@RequestBody PublishingCalendarService.Pause request, HttpServletRequest http) {
        audit(http); return calendar.pause(request);
    }
    @PostMapping("/youtube/connect")
    public Map<String, String> connect(HttpServletRequest http) { audit(http); return Map.of("url", calendar.connectYouTube()); }
    @PostMapping("/youtube/disconnect")
    public PublishingCalendarService.View disconnect(HttpServletRequest http) { audit(http); return calendar.disconnectYouTube(); }

    /** Google sends the browser back here. Only the one-time state created by the signed-in Director is accepted. */
    @GetMapping("/youtube/callback")
    public ResponseEntity<Void> callback(@RequestParam(required = false) String state, @RequestParam(required = false) String code) {
        String result;
        try { calendar.finishYouTube(state, code); result = "connected"; }
        catch (PublishingException | IllegalStateException e) { result = "failed"; }
        return ResponseEntity.status(HttpStatus.SEE_OTHER).cacheControl(CacheControl.noStore()).header("Referrer-Policy", "no-referrer")
                .location(URI.create("/#/calendar?youtube=" + result)).build();
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> rejected(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).cacheControl(CacheControl.noStore())
                .body(Map.of("message", e.getReason() == null ? "The request was not accepted." : e.getReason()));
    }

    private static UUID audit(HttpServletRequest request) {
        if (!(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?, ?> receipt) || !(receipt.get("auditId") instanceof UUID id))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Audited Director request required.");
        return id;
    }
}
