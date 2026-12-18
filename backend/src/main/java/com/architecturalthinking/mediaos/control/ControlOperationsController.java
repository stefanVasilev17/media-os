package com.architecturalthinking.mediaos.control;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
public class ControlOperationsController {
    private final ControlDelegationService delegation;
    private final ControlExecutionService execution;
    public ControlOperationsController(ControlDelegationService delegation,ControlExecutionService execution){this.delegation=delegation;this.execution=execution;}
    record Delegation(String mode,String token){}
    record Code(int lower,int upper,String token){}
    @PostMapping("/api/v1/episodes/{episodeId}/control/tasks/{task}/delegation/preview")
    public Object preview(@PathVariable UUID episodeId,@PathVariable UUID task,@RequestBody Delegation input,HttpServletRequest request){audit(request);return delegation.preview(episodeId,task,input.mode());}
    @PostMapping("/api/v1/episodes/{episodeId}/control/tasks/{task}/delegation/apply")
    public Object apply(@PathVariable UUID episodeId,@PathVariable UUID task,@RequestBody Delegation input,HttpServletRequest request){return delegation.apply(episodeId,task,input.mode(),input.token(),audit(request));}
    @PostMapping("/api/v1/control/development/tasks/{task}/delegation/preview")
    public Object devPreview(@PathVariable UUID task,@RequestBody Delegation input,HttpServletRequest request){audit(request);return delegation.preview(null,task,input.mode());}
    @PostMapping("/api/v1/control/development/tasks/{task}/delegation/apply")
    public Object devApply(@PathVariable UUID task,@RequestBody Delegation input,HttpServletRequest request){return delegation.apply(null,task,input.mode(),input.token(),audit(request));}
    @PostMapping("/api/v1/control/development/tasks/{task}/code/preview")
    public Object codePreview(@PathVariable UUID task,@RequestBody Code input,HttpServletRequest request){audit(request);return execution.preview(task,new ControlExecutionService.Spec(input.lower(),input.upper()));}
    @PostMapping("/api/v1/control/development/tasks/{task}/code/queue")
    public Object codeQueue(@PathVariable UUID task,@RequestBody Code input,HttpServletRequest request){return execution.queue(task,new ControlExecutionService.Spec(input.lower(),input.upper()),input.token(),audit(request));}
    @GetMapping("/api/v1/control/development/tasks/{task}/code")
    public Object code(@PathVariable UUID task){return Map.of("enabled",execution.enabled(),"job",execution.job(task).map(Object.class::cast).orElse(Map.of()));}
    private UUID audit(HttpServletRequest request){
        DirectorIdentity.requireDirector();
        if(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> m&&m.get("auditId") instanceof UUID id)return id;
        throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited preflight required.");
    }
}
