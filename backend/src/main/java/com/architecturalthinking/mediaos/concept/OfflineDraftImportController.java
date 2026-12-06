package com.architecturalthinking.mediaos.concept;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
@RequestMapping("/api/v1/concept-batches/{id}/feedback-revision/{packet}/offline-v2/import")
@ConditionalOnProperty(name={"mediaos.concept-studio.enabled","mediaos.concept-director-feedback.enabled",
    "mediaos.concept-feedback-revision.enabled","mediaos.concept-feedback-aware-v2.enabled",
    "mediaos.concept-offline-draft-import.enabled"},havingValue="true")
public class OfflineDraftImportController {
    private final OfflineDraftImportService service;
    public OfflineDraftImportController(OfflineDraftImportService service){this.service=service;}
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ProblemDetail> importRejected(ResponseStatusException failure) {
        return ResponseEntity.status(failure.getStatusCode()).cacheControl(CacheControl.noStore())
                .body(failure.getBody());
    }
    @PostMapping public ResponseEntity<OfflineDraftImportService.Receipt> importDraft(@PathVariable UUID id,@PathVariable UUID packet,
            @RequestBody OfflineDraftImportService.Command input,HttpServletRequest request){
        DirectorIdentity.requireDirector();
        if(!(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> m)||!Boolean.TRUE.equals(m.get("passed"))||!(m.get("auditId") instanceof UUID audit))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited Director preflight required.");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.importDraft(id,packet,input,audit));
    }
}
