package com.architecturalthinking.mediaos.workflow;

import java.util.*;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;

/** A bounded visual-only revision proposal. Not a persistent revision, approval or queue token. */
public final class SceneSpecRevision {
    private SceneSpecRevision() {}

    public record Request(UUID requestId, String expectedPreviewSha256, String nodeId,
                          int centerX, int top, int width, int height, String feedback) {}
    public record Impact(List<String> changedNodes, List<String> changedFlows,
                         int unchangedNodes, int unchangedFlows, List<String> laterShotsForContinuityReview,
                         boolean assemblyReviewRequired) {}
    public record Draft(UUID requestId, String parentPreviewSha256, String draftSha256,
                        String feedback, SceneSpec sceneSpec, Plan plan, Impact impact) {}
    public record Result(String status, Draft draft, List<String> blockers,
                         boolean canApply, boolean canQueueRender, boolean canDispatchAi) {}

    static Result blocked(String blocker) {
        return new Result("BLOCKED",null,List.of(blocker),false,false,false);
    }

    /** Called with an authenticated, server-owned snapshot; no trust is assigned to request metadata. */
    public static Result propose(UUID packageId, String sourceSha, int shotCount,
                                 SceneSpec original, VerifiedInputs input, ScenePlanPreview.Reference reference,
                                 ScenePlanPreview.Result baseline, boolean protectedDownstream,
                                 boolean activeWork, Request request, AssetResolver resolver) {
        if(input==null || !SceneProductionPreflight.eligible(input.episodeKey()))
            return blocked("PROTECTED_OR_SYNTHETIC_EPISODE");
        if(!"SHOT01".equals(input.shotKey()) || shotCount<1 || shotCount>40)
            return blocked("PREDECESSOR_CONTINUITY_OR_INVENTORY_NOT_VERIFIED");
        if(protectedDownstream)return blocked("PROTECTED_DOWNSTREAM_LOCK_OR_APPROVAL");
        if(activeWork)return blocked("ACTIVE_SHARED_RENDER_WORK");
        if(request==null || request.requestId()==null || !SceneSpecIntake.sha(request.expectedPreviewSha256())
                || request.nodeId()==null || !request.nodeId().matches("[A-Za-z][A-Za-z0-9_-]{0,49}")
                || request.feedback()==null || request.feedback().length()>4000
                || request.feedback().strip().length()<12 || request.feedback().indexOf('\0')>=0)
            return blocked("INVALID_SCOPED_REVISION_REQUEST");
        if(baseline==null || !"PLAN_PREVIEW_ONLY".equals(baseline.status()) || baseline.plan()==null
                || baseline.canQueueRender() || baseline.canDispatchAi()
                || !request.expectedPreviewSha256().equals(baseline.previewSha256()))
            return blocked("STALE_OR_INVALID_BASE_PREVIEW");
        // Recreate the baseline from the same server context, not from caller-provided geometry or timing.
        var verified=ScenePlanPreview.prepare(packageId,sourceSha,original,input,reference,false,true,resolver);
        if(!verified.equals(baseline))return blocked("BASE_PREVIEW_CONTEXT_MISMATCH");
        Node target=original.nodes().stream().filter(n->n.id().equals(request.nodeId())).findFirst().orElse(null);
        if(target==null)return blocked("UNKNOWN_REVISION_NODE");
        Node updated=new Node(target.id(),target.assetKey(),target.label(),request.centerX(),request.top(),
                request.width(),request.height(),target.revealCue());
        if(updated.equals(target))return blocked("NO_VISUAL_CHANGE");
        var nodes=original.nodes().stream().map(n->n.id().equals(target.id())?updated:n).toList();
        Set<String> assets=new HashSet<>();
        original.nodes().forEach(n->assets.add(n.assetKey()));
        original.flows().forEach(f->assets.add(f.assetKey()));
        SceneSpec candidate;
        Plan plan;
        try {
            // Old image approval cannot authorize new geometry. New prototype selection is required.
            candidate=SceneSpecIntake.validate(input.episodeKey(),new SceneSpecIntake.Draft(nodes,original.flows(),null),
                    input.verifiedCues().stream().map(Cue::beatId).toList(),assets);
            plan=new DeterministicScenePlanner().compile(candidate,input,resolver);
        } catch(IllegalArgumentException ex) { return blocked("INVALID_OR_UNSUPPORTED_REVISED_GEOMETRY"); }
        Plan previous=baseline.plan();
        if(plan.durationInFrames()!=previous.durationInFrames()
                || plan.nodes().size()!=previous.nodes().size() || plan.flows().size()!=previous.flows().size())
            return blocked("REVISION_CHANGED_UNRELATED_PLAN_IDENTITY");
        List<String> changedNodes=new ArrayList<>(),changedFlows=new ArrayList<>();
        for(int i=0;i<plan.nodes().size();i++) {
            var before=previous.nodes().get(i); var after=plan.nodes().get(i);
            if(!before.id().equals(after.id()) || !before.component().equals(after.component())
                    || !before.blob().equals(after.blob()) || !before.label().equals(after.label())
                    || before.revealStart()!=after.revealStart() || before.revealEnd()!=after.revealEnd())
                return blocked("REVISION_CHANGED_COMPONENT_OR_TIMING");
            if(!before.equals(after)) {
                if(!target.id().equals(after.id()))return blocked("REVISION_CHANGED_UNRELATED_NODE");
                changedNodes.add(after.id());
            }
        }
        for(int i=0;i<plan.flows().size();i++) {
            var before=previous.flows().get(i);var after=plan.flows().get(i);var flow=original.flows().get(i);
            if(!before.id().equals(after.id()) || !before.component().equals(after.component())
                    || !before.blob().equals(after.blob()) || before.startFrame()!=after.startFrame()
                    || before.endFrame()!=after.endFrame())return blocked("REVISION_CHANGED_COMPONENT_OR_TIMING");
            if(!before.equals(after)) {
                if(!target.id().equals(flow.from()) && !target.id().equals(flow.to()))
                    return blocked("REVISION_CHANGED_UNRELATED_FLOW");
                changedFlows.add(after.id());
            }
        }
        if(!changedNodes.equals(List.of(target.id())))return blocked("NO_SCOPED_PLAN_CHANGE");
        List<String> later=new ArrayList<>();
        for(int i=2;i<=shotCount;i++)later.add(String.format(Locale.ROOT,"SHOT%02d",i));
        var impact=new Impact(List.copyOf(changedNodes),List.copyOf(changedFlows),
                plan.nodes().size()-changedNodes.size(),plan.flows().size()-changedFlows.size(),List.copyOf(later),true);
        String note=request.feedback().strip();
        String digest=ScenePlanPreview.sha256("mediaos.scene-revision-draft.v1|"+request.requestId()+"|"
                +baseline.previewSha256()+"|"+plan.fingerprint()+"|"+shotCount+"|"+note);
        return new Result("REVISION_DRAFT_ONLY",new Draft(request.requestId(),baseline.previewSha256(),digest,note,candidate,plan,impact),
                List.of("NEW_PROTOTYPE_IMAGES_AND_DIRECTOR_SELECTION_REQUIRED",
                        "REVISION_PERSISTENCE_AND_APPROVAL_NOT_IMPLEMENTED",
                        "NATIVE_BUILD_AND_CONTINUITY_NOT_VERIFIED",
                        "NO_PRODUCTION_ADMISSION_OR_CPU_AUTHORIZATION"),false,false,false);
    }
}
