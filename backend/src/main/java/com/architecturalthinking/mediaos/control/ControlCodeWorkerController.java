package com.architecturalthinking.mediaos.control;
import com.architecturalthinking.mediaos.system.WorkloadCredentialService;
import com.architecturalthinking.mediaos.system.WorkloadIdentityFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/worker/control-code")
public class ControlCodeWorkerController {
    private final ControlExecutionService service;
    public ControlCodeWorkerController(ControlExecutionService service){this.service=service;}
    @PostMapping("/claim")
    public ResponseEntity<ControlExecutionService.Lease> claim(HttpServletRequest request){
        var lease=service.claim(worker(request));return lease==null?ResponseEntity.noContent().build():ResponseEntity.ok(lease);
    }
    @PostMapping("/{id}/complete")
    public Object complete(@PathVariable UUID id,@RequestBody ControlExecutionService.Result body,HttpServletRequest request){return service.complete(worker(request),id,body);}
    private static String worker(HttpServletRequest request){
        if(request.getAttribute(WorkloadIdentityFilter.VERIFIED_WORKER) instanceof WorkloadCredentialService.Identity identity&&"CONTROL_CODE".equals(identity.scope())&&identity.jobId()==null)return identity.workerId();
        throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Scoped code worker authorization required.");
    }
}
