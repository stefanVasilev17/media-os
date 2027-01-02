package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.workflow.DedicatedShotRender.CpuRequest;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Readiness, status and paid render for every SHOT with its own service. Episodes share SHOT numbers, so each
 * keeps its own path prefix. Which of these paths may be posted to is listed in EpisodeFactoryDirectorRoutes.
 */
@RestController
@RequestMapping("/api/v1/episode-packages/{packageId}/shots/{shotKey:SHOT\\d{2}}")
final class DedicatedShotRenderController {
    private static final Map<String, String> EPISODES = Map.of("", "EP004", "premium-", "EP005",
            "ep006-", "EP006", "ep007-", "EP007", "ep0072-", "EP0072");
    private static final String PREFIX = "{prefix:|premium-|ep006-|ep007-|ep0072-}";

    private final Map<String, DedicatedShotRender> shots;

    DedicatedShotRenderController(List<DedicatedShotRender> shots) {
        this.shots = shots.stream().collect(Collectors.toUnmodifiableMap(
                shot -> shot.composition().split("-SHOT")[0] + "/" + shot.composition().split("-")[1],
                Function.identity()));
    }

    @GetMapping(PREFIX + "render-readiness")
    Object readiness(@PathVariable UUID packageId, @PathVariable String shotKey, @PathVariable String prefix,
                     @RequestParam(defaultValue = "") String sourceCommit) {
        return shot(prefix, shotKey).readiness(packageId, sourceCommit);
    }

    @GetMapping(PREFIX + "render-status")
    Map<String, Object> status(@PathVariable UUID packageId, @PathVariable String shotKey,
                               @PathVariable String prefix) {
        return shot(prefix, shotKey).latest(packageId);
    }

    @PostMapping(PREFIX + "render")
    Map<String, Object> queue(@PathVariable UUID packageId, @PathVariable String shotKey,
                              @PathVariable String prefix, @RequestBody CpuRequest request, HttpServletRequest http) {
        DedicatedShotRender shot = shot(prefix, shotKey);
        if (!(http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?, ?> audit)
                || !(audit.get("auditId") instanceof UUID auditId))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Director authenticated audited " + shotKey + " CPU approval is required.");
        return shot.queue(packageId, request, auditId);
    }

    private DedicatedShotRender shot(String prefix, String shotKey) {
        DedicatedShotRender shot = shots.get(EPISODES.get(prefix) + "/" + shotKey);
        if (shot == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return shot;
    }
}
