package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.*;

/** Existing assembly lineage engine exposed as read-only inspection. No job insertion,
 * no Shorts extraction, independent private object byte verification, but no native pixel seam attestation. Legacy endpoints untouched. */
@RestController
@ConditionalOnProperty(name="mediaos.scene-plan.review-enabled",havingValue="true")
@RequestMapping("/api/v1/episode-packages/{packageId}/scene-plan")
class ScenePlanAssemblyReviewController {
    private final EpisodePackageSceneAdmissionService admission;
    private final ScenePlanProductionProofVerifier proof;
    private final JdbcClient jdbc;
    private final com.fasterxml.jackson.databind.ObjectMapper mapper;
    ScenePlanAssemblyReviewController(EpisodePackageSceneAdmissionService admission,ScenePlanProductionProofVerifier proof,JdbcClient jdbc,com.fasterxml.jackson.databind.ObjectMapper mapper){
        this.admission=admission;this.proof=proof;this.jdbc=jdbc;this.mapper=mapper;
    }
    record AssemblyReview(String status,AssemblyLineage.Review lineage,boolean canQueueAssembly,boolean canExtractShorts,List<String> blockers,List<ScenePlanBoundaryContinuity.Boundary> boundaries){}
    @GetMapping("/assembly-review")
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public AssemblyReview inspect(@PathVariable UUID packageId){
        var actor=DirectorIdentity.requireDirector();proof.requireRelease();
        var lineage=admission.inspectAssembly(packageId); // existing authenticated owner-scoped verification
        if(lineage.sequence()==null)return new AssemblyReview("BLOCKED",lineage,false,false,lineage.blockers(),List.of());
        var scope=ScenePlanDirectorReviewService.readScope(jdbc,packageId,false);
        var sequence=lineage.sequence();
        if(!ScenePlanDirectorReviewPolicy.progress(scope).complete()||!scope.packageId().equals(sequence.packageId())
                ||!scope.episodeKey().equals(sequence.episodeKey())||!scope.sourceSha256().equals(sequence.sourceSha256()))
            throw new IllegalStateException("ASSEMBLY_SCOPE_DRIFT");
        var evidence=proof.verifiedLockedPrefix(scope);
        if(evidence.size()!=sequence.windows().size())throw new IllegalStateException("ASSEMBLY_LOCK_INVENTORY_DRIFT");
        List<ScenePlanBoundaryContinuity.Boundary> boundaries=new ArrayList<>();
        int frame=0;long bytes=0;
        for(int i=0;i<evidence.size();i++){
            var locked=evidence.get(i);var media=locked.review().media();var window=sequence.windows().get(i);
            int end=Math.addExact(frame,media.frames());
            if(!media.shotKey().equals(window.shotKey())||!media.renderId().equals(window.renderId())
                    ||window.startFrame()!=frame||window.endFrame()!=end)throw new IllegalStateException("ASSEMBLY_WINDOW_DRIFT");
            frame=end;bytes=Math.addExact(bytes,media.bytes());
            if(i>0){
                var boundary=ScenePlanBoundaryContinuity.inspect(locked.wire());
                if(!"V2_STATE_MATCH_ONLY".equals(boundary.status()))throw new IllegalStateException("ASSEMBLY_BOUNDARY_STATE_DRIFT");
                boundaries.add(boundary);
            }
        }
        if(frame!=sequence.frames()||bytes!=sequence.bytes())throw new IllegalStateException("ASSEMBLY_TOTAL_DRIFT");
        var blockers=new ArrayList<>(lineage.blockers());blockers.add("GENERIC_ASSEMBLY_ADMISSION_AND_NATIVE_SEAMS_NOT_VERIFIED");
        return new AssemblyReview("ASSEMBLY_BYTE_VERIFIED_REVIEW_ONLY",lineage,false,false,List.copyOf(blockers),List.copyOf(boundaries));
    }
}
