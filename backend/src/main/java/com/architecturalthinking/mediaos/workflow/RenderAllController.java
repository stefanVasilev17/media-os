package com.architecturalthinking.mediaos.workflow;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

/** One approval renders every remaining SHOT in order; one LOCK seals the reviewed film. */
@RestController
@RequestMapping("/api/v1/episode-packages/{packageId}/render-all")
public class RenderAllController {
    private final RenderAllService runs;
    public RenderAllController(RenderAllService runs) { this.runs = runs; }

    private static UUID audit(HttpServletRequest http) {
        if (http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?, ?> receipt && receipt.get("auditId") instanceof UUID audit)
            return audit;
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Audited Director approval is required.");
    }

    @GetMapping
    public RenderAllService.State state(@PathVariable UUID packageId) { return runs.state(packageId); }

    @PostMapping
    public RenderAllService.State start(@PathVariable UUID packageId, @RequestBody RenderAllService.StartRequest request,
            HttpServletRequest http) { return runs.start(packageId, request, audit(http)); }

    @PostMapping("/stop")
    public RenderAllService.State stop(@PathVariable UUID packageId, @RequestBody RenderAllService.RunRequest request,
            HttpServletRequest http) { audit(http); return runs.stop(packageId, request); }

    @PostMapping("/close")
    public RenderAllService.State close(@PathVariable UUID packageId, @RequestBody RenderAllService.RunRequest request,
            HttpServletRequest http) { audit(http); return runs.close(packageId, request); }

    @PostMapping("/lock")
    public RenderAllService.State lock(@PathVariable UUID packageId, @RequestBody RenderAllService.LockRequest request,
            HttpServletRequest http) { return runs.lock(packageId, request, audit(http)); }
}
