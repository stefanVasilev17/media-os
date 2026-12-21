package com.architecturalthinking.mediaos.control;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
@RequestMapping("/api/v1/control/development/tasks/{task}")
public class ControlEngineeringController {
    private final ControlEngineeringService service;
    public ControlEngineeringController(ControlEngineeringService service){this.service=service;}
    record Consent(String token,String decision){}
    @PostMapping("/model/preview") public Object preview(@PathVariable UUID task,HttpServletRequest request){return service.preview(task,audit(request));}
    @PostMapping("/model/start") public Object start(@PathVariable UUID task,@RequestBody Consent body,HttpServletRequest request){return service.execute(task,body.token(),audit(request));}
    @GetMapping("/model") public Object draft(@PathVariable UUID task){return Map.of("draft",service.draft(task).map(Object.class::cast).orElse(Map.of()));}
    @PostMapping("/review/preview") public Object reviewPreview(@PathVariable UUID task,@RequestBody Consent body,HttpServletRequest request){return service.previewReview(task,body.decision(),audit(request));}
    @PostMapping("/review/apply") public Object review(@PathVariable UUID task,@RequestBody Consent body,HttpServletRequest request){return service.review(task,body.decision(),body.token(),audit(request));}
    @ExceptionHandler(ControlEngineeringService.ExecutionUncertain.class)
    public org.springframework.http.ResponseEntity<Map<String,String>> executionUncertain(){
        return org.springframework.http.ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("status","UNCERTAIN","message","Engineering result not confirmed; refresh to inspect the saved task. No automatic retry."));
    }
    private UUID audit(HttpServletRequest request){
        DirectorIdentity.requireDirector();
        if(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> m&&m.get("auditId") instanceof UUID id)return id;
        throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited preflight required.");
    }
}
