package com.architecturalthinking.mediaos.workflow;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/episode-packages/retired-media")
public class RetiredMediaController {
    private final RetiredMediaService media;

    public RetiredMediaController(RetiredMediaService media) {
        this.media = media;
    }

    @GetMapping
    public ResponseEntity<RetiredMediaService.Inventory> inventory() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(media.inventory());
    }

    @PostMapping("/delete")
    public RetiredMediaService.Inventory delete(@RequestBody RetiredMediaService.Deletion request, HttpServletRequest http) {
        if (!(http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?, ?> receipt)
                || !(receipt.get("auditId") instanceof UUID audit))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Audited Director request required.");
        return media.delete(request, audit);
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> rejected(ResponseStatusException refusal) {
        return ResponseEntity.status(refusal.getStatusCode()).cacheControl(CacheControl.noStore())
                .body(Map.of("message", refusal.getReason() == null ? "The request was not accepted." : refusal.getReason()));
    }
}
