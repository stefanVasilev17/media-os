package com.architecturalthinking.mediaos.workflow;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

/** Any episode, any SHOT. A new scene needs no new controller, route, worker branch or panel. */
@RestController
@RequestMapping("/api/v1/episode-packages/{packageId}/shots/{shotKey}/scene-render")
public class AuthoredSceneRenderController {
    private final AuthoredSceneRenderService scenes;
    public AuthoredSceneRenderController(AuthoredSceneRenderService scenes) { this.scenes = scenes; }

    @GetMapping
    public AuthoredSceneRenderService.State state(@PathVariable UUID packageId, @PathVariable String shotKey) {
        return scenes.state(packageId, shotKey);
    }

    @PostMapping
    public AuthoredSceneRenderService.State queue(@PathVariable UUID packageId, @PathVariable String shotKey,
            @RequestBody AuthoredSceneRenderService.RenderRequest request, HttpServletRequest http) {
        if (!(http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?, ?> receipt)
                || !(receipt.get("auditId") instanceof UUID audit))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Audited Director CPU approval is required.");
        return scenes.queue(packageId, shotKey, request, audit);
    }
}
