package com.architecturalthinking.mediaos.workflow;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

/** One approval generates every missing voice in order; one approval accepts the voices the Director heard. */
@RestController
@RequestMapping("/api/v1/episode-packages/{packageId}/voice-all")
public class VoiceAllController {
    private final VoiceAllService voices;
    public VoiceAllController(VoiceAllService voices) { this.voices = voices; }

    private static UUID audit(HttpServletRequest http) {
        if (http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?, ?> receipt && receipt.get("auditId") instanceof UUID audit)
            return audit;
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Audited Director approval is required.");
    }

    @GetMapping
    public VoiceAllService.State state(@PathVariable UUID packageId) { return voices.state(packageId); }

    @PostMapping
    public VoiceAllService.State start(@PathVariable UUID packageId, @RequestBody VoiceAllService.StartRequest request,
            HttpServletRequest http) { return voices.start(packageId, request, audit(http)); }

    @PostMapping("/stop")
    public VoiceAllService.State stop(@PathVariable UUID packageId, @RequestBody VoiceAllService.RunRequest request,
            HttpServletRequest http) { audit(http); return voices.stop(packageId, request); }

    @PostMapping("/approve")
    public VoiceAllService.State approve(@PathVariable UUID packageId, @RequestBody VoiceAllService.ApproveRequest request,
            HttpServletRequest http) { return voices.approve(packageId, request, audit(http)); }
}
