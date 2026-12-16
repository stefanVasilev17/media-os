package com.architecturalthinking.mediaos.workflow;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/episode-packages/{packageId}/shots/SHOT04")
public final class Ep0072Shot04DirectorRenderController {
    private final Ep0072Shot04DirectorRenderService renderer;
    public Ep0072Shot04DirectorRenderController(Ep0072Shot04DirectorRenderService renderer){this.renderer=renderer;}
    @GetMapping("/ep0072-render-readiness")
    public Ep0072Shot04DirectorRenderService.Readiness readiness(@PathVariable UUID packageId){return renderer.readiness(packageId);}
    @GetMapping("/ep0072-render-status")
    public Map<String,Object> status(@PathVariable UUID packageId){return renderer.latest(packageId);}
    @PostMapping("/ep0072-render")
    public Map<String,Object> queue(@PathVariable UUID packageId,@RequestBody Ep0072Shot04DirectorRenderService.CpuRequest request,HttpServletRequest http){
        if(!(http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> audit)||!(audit.get("auditId") instanceof UUID auditId))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited Director CPU approval required.");
        return renderer.queue(packageId,request,auditId);
    }
}
