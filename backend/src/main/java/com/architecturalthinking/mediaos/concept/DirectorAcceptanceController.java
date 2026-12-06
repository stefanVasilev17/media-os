package com.architecturalthinking.mediaos.concept;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
@RequestMapping("/api/v1/concept-batches/{id}/director-acceptance")
@ConditionalOnProperty(name={"mediaos.concept-studio.enabled","mediaos.concept-director-feedback.enabled",
    "mediaos.concept-feedback-revision.enabled","mediaos.concept-feedback-aware-v2.enabled",
    "mediaos.concept-offline-draft-import.enabled","mediaos.concept-director-acceptance.enabled"},havingValue="true")
public class DirectorAcceptanceController {
    private final ConceptStudioService studio;
    public DirectorAcceptanceController(ConceptStudioService studio){this.studio=studio;}
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ProblemDetail> rejected(ResponseStatusException failure){
        return ResponseEntity.status(failure.getStatusCode()).cacheControl(CacheControl.noStore()).body(failure.getBody());
    }
    @GetMapping public ResponseEntity<DirectorAcceptanceStore.View> view(@PathVariable UUID id){
        DirectorIdentity.requireDirector();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(studio.acceptanceView(id));
    }
    @PostMapping public ResponseEntity<DirectorAcceptanceStore.Decision> decide(@PathVariable UUID id,
            @RequestBody DirectorAcceptanceStore.Command command,HttpServletRequest request){
        DirectorIdentity.requireDirector();
        if(!(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> m)||!Boolean.TRUE.equals(m.get("passed"))||!(m.get("auditId") instanceof UUID audit))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited Director preflight required.");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(studio.decideAcceptance(id,command,audit));
    }
}
