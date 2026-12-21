package com.architecturalthinking.mediaos.control;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
@RequestMapping("/api/v1/control/development/runs")
public class ControlAutonomousController {
    private final ControlAutonomousService service;
    public ControlAutonomousController(ControlAutonomousService service){this.service=service;}
    record Start(ControlAutonomousService.Input task,String token){}
    record DeploymentApproval(String commitSha){}
    @GetMapping public Object list(){return service.view();}
    @GetMapping("/{run}") public Object get(@PathVariable UUID run){return service.get(run);}
    @GetMapping("/{run}/feedback") public Object feedback(@PathVariable UUID run){return service.feedback(run);}
    @PostMapping("/preview") public Object preview(@RequestBody ControlAutonomousService.Input task,HttpServletRequest request){return service.preview(task,audit(request));}
    @PostMapping("/start") public Object start(@RequestBody Start body,HttpServletRequest request){return service.start(body.task(),body.token(),audit(request));}
    @PostMapping("/{run}/cancel") public Object cancel(@PathVariable UUID run,HttpServletRequest request){return service.cancel(run,audit(request));}
    @PostMapping("/{run}/deploy") public Object deploy(@PathVariable UUID run,@RequestBody DeploymentApproval body,HttpServletRequest request){
        return service.approveDeployment(run,body.commitSha(),audit(request));
    }
    private UUID audit(HttpServletRequest request){
        if(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> m&&m.get("auditId") instanceof UUID id)return id;
        throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited engineering preflight required.");
    }
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String,String>> failure(ResponseStatusException e){
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("message","Engineering request rejected; refresh task state."));
    }
}
