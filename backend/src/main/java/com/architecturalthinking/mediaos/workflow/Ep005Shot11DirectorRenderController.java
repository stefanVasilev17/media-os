package com.architecturalthinking.mediaos.workflow;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/episode-packages/{packageId}/shots/SHOT11")
public final class Ep005Shot11DirectorRenderController {
    private final Ep005Shot11DirectorRenderService renderer;

    public Ep005Shot11DirectorRenderController(Ep005Shot11DirectorRenderService renderer) {
        this.renderer=renderer;
    }

    @GetMapping("/premium-render-readiness")
    public Ep005Shot11DirectorRenderService.Readiness readiness(
            @PathVariable UUID packageId,
            @RequestParam(defaultValue="") String sourceCommit) {
        return renderer.readiness(packageId,sourceCommit);
    }

    @PostMapping("/premium-render")
    public Map<String,Object> queue(
            @PathVariable UUID packageId,
            @RequestBody Ep005Shot11DirectorRenderService.CpuRequest request,
            HttpServletRequest http) {
        Object attr=http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT");
        if(!(attr instanceof Map<?,?> audit)
                ||!(audit.get("auditId") instanceof UUID auditId))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Director authenticated audited CPU render approval is required.");
        return renderer.queue(packageId,request,auditId);
    }
}
