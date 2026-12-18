package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/control/development/tasks/{task}/github")
public class ControlGitHubController {
    private final ControlGitHubService service;
    public ControlGitHubController(ControlGitHubService service){this.service=service;}
    record Consent(String token){}
    @GetMapping public Object status(@PathVariable UUID task){
        DirectorIdentity.requireDirector();
        return Map.of("enabled",service.available(),"publication",service.status(task).map(Object.class::cast).orElse(Map.of()));
    }
    @PostMapping("/preview") public Object preview(@PathVariable UUID task,HttpServletRequest request){
        return service.preview(task,audit(request));
    }
    @PostMapping("/publish") public Object publish(@PathVariable UUID task,@RequestBody Consent body,HttpServletRequest request){
        return service.publish(task,body.token(),audit(request));
    }
    @PostMapping("/feedback") public Object feedback(@PathVariable UUID task,HttpServletRequest request){return service.feedback(task,audit(request));}
    private UUID audit(HttpServletRequest request){
        DirectorIdentity.requireDirector();
        if(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> m&&m.get("auditId") instanceof UUID id)return id;
        throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited preflight required.");
    }
}
