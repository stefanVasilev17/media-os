package com.architecturalthinking.mediaos.control;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
public class ControlCenterController {
    private final ControlCenterService service;
    public ControlCenterController(ControlCenterService service){this.service=service;}
    record Intake(String agent,String instruction,UUID requestId,UUID parentTaskId){}
    record Action(String tool,String token){}
    @GetMapping("/api/v1/episodes/{episodeId}/control")
    public Object episode(@PathVariable UUID episodeId,@RequestParam(defaultValue="director") String agent,@RequestParam(required=false) UUID task){
        return service.view(episodeId,agent,task);
    }
    @GetMapping("/api/v1/control/development")
    public Object development(@RequestParam(defaultValue="development") String agent,@RequestParam(required=false) UUID task){
        return service.view(null,agent,task);
    }
    @PostMapping("/api/v1/episodes/{episodeId}/control/tasks")
    public Object enqueue(@PathVariable UUID episodeId,@RequestBody Intake body,HttpServletRequest request){
        return service.enqueue(episodeId,body.agent(),body.instruction(),body.requestId(),body.parentTaskId(),audit(request));
    }
    @PostMapping("/api/v1/control/development/tasks")
    public Object develop(@RequestBody Intake body,HttpServletRequest request){
        return service.enqueue(null,body.agent(),body.instruction(),body.requestId(),body.parentTaskId(),audit(request));
    }
    @PostMapping("/api/v1/episodes/{episodeId}/control/tasks/{task}/actions/{action}")
    public Object action(@PathVariable UUID episodeId,@PathVariable UUID task,@PathVariable String action,@RequestBody Action body,HttpServletRequest request){
        return service.action(episodeId,task,action,body.tool(),body.token(),audit(request));
    }
    @ExceptionHandler(ControlPackagePlanningModelService.ExecutionUncertain.class)
    public org.springframework.http.ResponseEntity<Map<String,String>> packageExecutionUncertain(){
        return org.springframework.http.ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("status","UNCERTAIN","message","Planning result not confirmed; no automatic retry."));
    }
    private UUID audit(HttpServletRequest request){
        DirectorIdentity.requireDirector();
        if(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> m&&m.get("auditId") instanceof UUID id)return id;
        throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited preflight required.");
    }
}
