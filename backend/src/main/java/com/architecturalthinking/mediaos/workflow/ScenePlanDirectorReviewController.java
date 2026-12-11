package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

/** Source-only API; never registered under default configuration. No enqueue from LOCK. */
@RestController
@ConditionalOnProperty(name="mediaos.scene-plan.review-enabled",havingValue="true")
@RequestMapping("/api/v1/episode-packages/{packageId}/shots/{shotKey}/scene-plan")
final class ScenePlanDirectorReviewController {
    private final ScenePlanDirectorReviewService service;
    private final ScenePlanProductionProofVerifier proof;
    ScenePlanDirectorReviewController(ScenePlanDirectorReviewService service,ScenePlanProductionProofVerifier proof){this.service=service;this.proof=proof;}
    record LockRequest(UUID renderId,String expectedReviewSha256,boolean confirmLock){}
    record CorrectionRequest(UUID renderId,ScenePlanVisualRevision.Request correction){}
    @GetMapping("/review/{renderId}")
    ScenePlanDirectorReviewPolicy.Review review(@PathVariable UUID packageId,@PathVariable String shotKey,@PathVariable UUID renderId){
        return guarded(()->service.review(packageId,shotKey,renderId));
    }
    @GetMapping("/revisions")
    List<ScenePlanVisualRevision.Draft> history(@PathVariable UUID packageId,@PathVariable String shotKey){
        return guarded(()->service.revisionHistory(packageId,shotKey));
    }
    @PostMapping("/lock")
    ScenePlanDirectorReviewService.LockResult lock(@PathVariable UUID packageId,@PathVariable String shotKey,@RequestBody LockRequest body,HttpServletRequest request){
        return guarded(()->{if(body==null||body.renderId()==null)throw new IllegalArgumentException("LOCK_IDENTITY_REQUIRED");
            return service.lock(packageId,shotKey,body.renderId(),body.expectedReviewSha256(),body.confirmLock(),audit(request));});
    }
    @PostMapping("/correction")
    ScenePlanVisualRevision.Draft correction(@PathVariable UUID packageId,@PathVariable String shotKey,@RequestBody CorrectionRequest body,HttpServletRequest request){
        return guarded(()->{if(body==null)throw new IllegalArgumentException("CORRECTION_REQUIRED");
            return service.saveCorrection(packageId,shotKey,body.renderId(),body.correction(),audit(request));});
    }
    static UUID audit(HttpServletRequest request){
        if(!(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> m)||!(m.get("auditId") instanceof UUID id))throw new IllegalStateException("AUDITED_DIRECTOR_REQUEST_REQUIRED");return id;
    }
    private <T> T guarded(java.util.function.Supplier<T> action){
        DirectorIdentity.requireDirector();
        try{proof.requireRelease();return action.get();}
        catch(IllegalArgumentException|IllegalStateException failure){
            // Avoid exposing SQL, storage keys or internal stack traces.
            String reason=failure.getMessage();
            throw new ResponseStatusException(HttpStatus.CONFLICT,reason!=null&&reason.matches("[A-Z0-9_]{3,100}")?reason:"SCENE_PLAN_REVIEW_BLOCKED");
        }
    }
}
