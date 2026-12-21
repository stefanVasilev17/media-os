package com.architecturalthinking.mediaos.control;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;
import java.util.UUID;

@RestController
@ConditionalOnProperty(name="mediaos.ai.control-engineering.ongoing-enabled", havingValue="true")
@RequestMapping("/api/v1/control/development/tasks")
public class ControlEngineeringController {
    private final ControlEngineeringService service;
    public ControlEngineeringController(ControlEngineeringService service) {this.service=service;}
    public record Consent(String token) {}
    public record Instruction(String instruction) {}
    @PostMapping public Map<String,Object> queue(@RequestBody Instruction body,HttpServletRequest request) {
        return service.queue(body.instruction(),audit(request));
    }
    @PostMapping("/{task}/model/preview") public ControlEngineeringService.PaidPreview preview(@PathVariable UUID task,HttpServletRequest request) {
        return service.preview(task,audit(request));
    }
    @PostMapping("/{task}/model/start") public ControlEngineeringService.Draft start(@PathVariable UUID task,@RequestBody Consent body,HttpServletRequest request) {
        return service.execute(task,body.token(),audit(request));
    }
    private static UUID audit(HttpServletRequest request) {
        if(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> map && map.get("auditId") instanceof UUID id) return id;
        throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited engineering preflight required.");
    }
}
