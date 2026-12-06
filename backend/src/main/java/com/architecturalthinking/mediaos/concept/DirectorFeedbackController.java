package com.architecturalthinking.mediaos.concept;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
@RequestMapping("/api/v1/concept-batches/{id}/feedback")
public class DirectorFeedbackController {
    private final DirectorFeedbackService service;
    public DirectorFeedbackController(DirectorFeedbackService service){this.service=service;}
    public record ReviewCommand(UUID feedbackId,DirectorFeedbackContract.ReviewInput review){}
    @GetMapping
    public ResponseEntity<DirectorFeedbackService.History> history(@PathVariable UUID id){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.history(id));
    }
    @PostMapping
    public ResponseEntity<DirectorFeedbackService.History> add(@PathVariable UUID id,@RequestBody DirectorFeedbackContract.Input input,HttpServletRequest request){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.add(id,input,audit(request)));
    }
    @PostMapping("/review")
    public ResponseEntity<DirectorFeedbackService.History> review(@PathVariable UUID id,@RequestBody ReviewCommand input,HttpServletRequest request){
        UUID audit=audit(request);
        if(input==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Review required.");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.review(id,input.feedbackId(),input.review(),audit));
    }
    private UUID audit(HttpServletRequest request){
        DirectorIdentity.requireDirector();
        if(!(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> m)||!(m.get("auditId") instanceof UUID id))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited Director preflight required.");
        return id;
    }
}
