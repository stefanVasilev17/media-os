package com.architecturalthinking.mediaos.concept;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
@RequestMapping("/api/v1/concept-batches/{id}/feedback-revision")
public class FeedbackRevisionController {
    private final FeedbackRevisionService service;
    public FeedbackRevisionController(FeedbackRevisionService service){this.service=service;}
    @GetMapping public ResponseEntity<List<FeedbackRevisionService.Summary>> list(@PathVariable UUID id){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.list(id));
    }
    @GetMapping("/{packet}") public ResponseEntity<FeedbackRevisionService.Packet> read(@PathVariable UUID id,@PathVariable UUID packet){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.read(id,packet));
    }
    @PostMapping public ResponseEntity<FeedbackRevisionService.Packet> seal(@PathVariable UUID id,@RequestBody FeedbackRevisionService.Seal input,HttpServletRequest request){
        DirectorIdentity.requireDirector();
        if(!(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> m)||!Boolean.TRUE.equals(m.get("passed"))||!(m.get("auditId") instanceof UUID audit))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited Director preflight required.");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.seal(id,input,audit));
    }
}
