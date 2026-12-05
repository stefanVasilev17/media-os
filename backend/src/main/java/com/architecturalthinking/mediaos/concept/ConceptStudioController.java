
package com.architecturalthinking.mediaos.concept;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
@RequestMapping("/api/v1/concept-batches")
public class ConceptStudioController {
    private final ConceptStudioService service;
    public ConceptStudioController(ConceptStudioService service){this.service=service;}
    @GetMapping("/capability") public Map<String,Object> capability(){return service.capability();}
    @GetMapping("/next-number") public Map<String,String> nextNumber(){return service.nextNumber();}
    @GetMapping public List<Map<String,Object>> list(){return service.list();}
    @GetMapping("/{id}") public Map<String,Object> get(@PathVariable UUID id){return service.get(id);}
    @PostMapping public Map<String,Object> create(@RequestBody ConceptContract.BatchInput input,HttpServletRequest request){return service.create(input,audit(request));}
    @PostMapping("/{id}/revisions") public Map<String,Object> revise(@PathVariable UUID id,@RequestBody ConceptContract.RevisionInput input,HttpServletRequest request){return service.revise(id,input,audit(request));}
    @PostMapping("/{id}/approve") public Map<String,Object> approve(@PathVariable UUID id,@RequestBody ConceptContract.ApprovalInput input,HttpServletRequest request){return service.approve(id,input,audit(request));}
    private UUID audit(HttpServletRequest request){
        if(!(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> m)||!(m.get("auditId") instanceof UUID id))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited Director preflight required.");
        return id;
    }
}
