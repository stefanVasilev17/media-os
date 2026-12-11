package com.architecturalthinking.mediaos.workflow;

import java.util.*;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;
import static com.architecturalthinking.mediaos.workflow.ScenePlanDirectorReviewPolicy.*;

/** Compile real geometry changes with the canonical planner. Server-owned contexts only.
 * A draft is not render authorization. Prototype/continuity receipts must originate in the
 * actual admission/worker verifier, never from a Director request body.
 */
final class ScenePlanVisualRevision {
    private ScenePlanVisualRevision() {}
    record Request(UUID requestId, String expectedReviewSha256, String nodeId,
                   int centerX, int top, int width, int height, String feedback) {}
    record Context(UUID packageId, String sourceSha256, String chainSha256,
                   SceneSpec spec, VerifiedInputs input, Set<String> declaredAssets,
                   AssetResolver resolver, String renderedRevisionSha256, Predecessor predecessor) {
        // Preserve the existing V1 call sites. Later shots MUST supply verified predecessor data.
        Context(UUID packageId,String sourceSha256,String chainSha256,SceneSpec spec,VerifiedInputs input,
                Set<String> declaredAssets,AssetResolver resolver,String renderedRevisionSha256){
            this(packageId,sourceSha256,chainSha256,spec,input,declaredAssets,resolver,renderedRevisionSha256,null);
        }
    }
    record Voice(UUID takeId, int scriptRevision, String narrationSha256, String audioSha256,
                 String alignmentSha256) {}
    record Draft(UUID packageId, String episodeKey, String shotKey, String sourceSha256,
                 int ordinal, UUID parentRequestId, String parentRevisionSha256,
                 UUID parentRenderId, String parentVideoSha256, String parentPlanSha256,
                 String predecessorChainSha256, String predecessorStateSha256,
                 String previousPrototypeSha256, Voice voice, Request request,
                 SceneSpec spec, String draftPlanSha256, String revisionSha256) {}
    record PrototypeReceipt(String bindingSha256, SceneSpecIntake.PrototypeSelection selection) {}
    record AdmissionPlan(UUID packageId, String shotKey, String sourceSha256, String chainSha256,
                         String revisionSha256, Voice voice, SceneSpec spec, Plan plan, ContinuedPlan continuedWire) {}

    static Draft revise(Scope scope, Review review, Context context, Draft latest, Request request) {
        require(request != null && request.requestId()!=null && sha(request.expectedReviewSha256())
                && request.nodeId()!=null && request.nodeId().matches("[A-Za-z][A-Za-z0-9_-]{0,49}")
                && request.feedback()!=null && request.feedback().strip().length()>=12
                && request.feedback().length()<=4000 && request.feedback().indexOf('\0')<0,
                "INVALID_REVISION_REQUEST");
        confirm(review, request.expectedReviewSha256(), true);
        Plan before = reviewedPlan(scope,review,context,latest);
        SceneSpec base=context.spec();
        Node target=base.nodes().stream().filter(n->n.id().equals(request.nodeId())).findFirst()
                .orElseThrow(()->new IllegalArgumentException("UNKNOWN_REVISION_NODE"));
        require(context.predecessor()==null||context.predecessor().plan().nodes().stream().noneMatch(n->n.id().equals(target.id())),"LOCKED_PREDECESSOR_NODE_IMMUTABLE");
        Node changed=new Node(target.id(),target.assetKey(),target.label(),request.centerX(),request.top(),
                request.width(),request.height(),target.revealCue());
        require(!target.equals(changed),"NO_VISUAL_CHANGE");
        var nodes=base.nodes().stream().map(n->n.id().equals(target.id())?changed:n).toList();
        SceneSpec candidate=SceneSpecIntake.validate(scope.episodeKey(),new SceneSpecIntake.Draft(nodes,base.flows(),null),
                beats(context),context.declaredAssets());
        Plan after=compile(candidate,context);
        require(before.durationInFrames()==after.durationInFrames(),"TIMING_CHANGED");
        for(int i=0;i<before.nodes().size();i++) {
            var old=before.nodes().get(i);var now=after.nodes().get(i);
            if(!old.id().equals(target.id())) require(old.equals(now),"UNRELATED_NODE_CHANGED");
            else require(old.id().equals(now.id())&&old.component().equals(now.component())&&old.blob().equals(now.blob())
                    &&old.label().equals(now.label())&&old.revealStart()==now.revealStart()&&old.revealEnd()==now.revealEnd(),
                    "TARGET_IDENTITY_OR_TIMING_CHANGED");
        }
        for(int i=0;i<before.flows().size();i++) {
            var old=before.flows().get(i);var now=after.flows().get(i);var flow=base.flows().get(i);
            if(!flow.from().equals(target.id())&&!flow.to().equals(target.id())) require(old.equals(now),"UNRELATED_FLOW_CHANGED");
            else require(old.id().equals(now.id())&&old.component().equals(now.component())&&old.blob().equals(now.blob())
                    &&old.startFrame()==now.startFrame()&&old.endFrame()==now.endFrame(),"FLOW_IDENTITY_OR_TIMING_CHANGED");
        }
        Media m=review.media();
        int ordinal=latest==null?1:Math.addExact(latest.ordinal(),1);
        require(ordinal<=100,"REVISION_LIMIT_REACHED");
        Draft unsigned=new Draft(scope.packageId(),scope.episodeKey(),m.shotKey(),scope.sourceSha256(),ordinal,
                latest==null?null:latest.request().requestId(),latest==null?null:latest.revisionSha256(),
                m.renderId(),m.videoSha256(),before.fingerprint(),chainSha256(scope),context.input().predecessorStateSha256(),
                base.selectedPrototypeSha256(),voice(context.input()),request,candidate,after.fingerprint(),null);
        return withDigest(unsigned,digest(unsigned));
    }

    static Plan reviewedPlan(Scope scope, Review review, Context context, Draft latest) {
        checkContext(scope,context);
        require(review!=null&&review.media()!=null&&sha(review.reviewSha256())&&sha(review.planSha256()),"INVALID_REVIEW");
        Media m=review.media();
        require(scope.packageId().equals(m.packageId())&&scope.episodeKey().equals(m.episodeKey())
                &&scope.sourceSha256().equals(m.sourceSha256())&&context.input().shotKey().equals(m.shotKey())
                &&chainSha256(scope).equals(review.predecessorChainSha256())
                &&voice(context.input()).equals(new Voice(m.voiceTakeId(),m.scriptRevision(),m.narrationSha256(),m.audioSha256(),m.alignmentSha256())),
                "REVIEW_CONTEXT_DRIFT");
        require(sha(context.spec().selectedPrototypeSha256()),"REVIEWED_PROTOTYPE_MISSING");
        Plan current=compile(context.spec(),context);
        require(current.fingerprint().equals(review.planSha256())&&current.durationInFrames()==m.frames(),"REVIEWED_PLAN_MISMATCH");
        if(latest==null) require(context.renderedRevisionSha256()==null,"UNRECORDED_RENDER_REVISION");
        else {
            require(latest.revisionSha256().equals(context.renderedRevisionSha256()),"SUPERSEDED_RENDER");
            verifyDraft(scope,context,latest);
            require(latest.spec().equals(withoutPrototype(context.spec())),"RENDERED_REVISION_SPEC_MISMATCH");
            require(!latest.previousPrototypeSha256().equals(context.spec().selectedPrototypeSha256()),"OLD_PROTOTYPE_REUSED");
        }
        return current;
    }

    /** Build the actual revised plan for the existing queue; the caller must still verify
     * the image bytes, native worker, paid budget and atomically admit using Execution 02. */
    static AdmissionPlan compileNext(Scope scope,Context context,Draft latest,PrototypeReceipt receipt) {
        checkContext(scope,context);
        require(context.renderedRevisionSha256()==null,"ADMISSION_CONTEXT_MUST_BE_ORIGINAL");
        require(receipt!=null&&receipt.selection()!=null,"MISSING_PROTOTYPE_RECEIPT");
        SceneSpec source=latest==null?context.spec():latest.spec();
        if(latest!=null) verifyDraft(scope,context,latest);
        String binding=latest==null?compile(source,context).fingerprint():latest.revisionSha256();
        require(binding.equals(receipt.bindingSha256()),"STALE_PROTOTYPE_RECEIPT");
        SceneSpec approved=SceneSpecIntake.validate(scope.episodeKey(),
                new SceneSpecIntake.Draft(source.nodes(),source.flows(),receipt.selection()),beats(context),context.declaredAssets());
        if(latest==null) require(Objects.equals(source.selectedPrototypeSha256(),approved.selectedPrototypeSha256()),"ORIGINAL_PROTOTYPE_MISMATCH");
        else require(!latest.previousPrototypeSha256().equals(approved.selectedPrototypeSha256()),"OLD_PROTOTYPE_REUSED");
        ContinuedPlan wire=context.predecessor()==null?null:new DeterministicScenePlanner().compileContinued(approved,context.input(),context.resolver(),context.predecessor());
        Plan plan=wire==null?compile(approved,context):wire.plan();
        return new AdmissionPlan(scope.packageId(),context.input().shotKey(),scope.sourceSha256(),chainSha256(scope),
                latest==null?null:latest.revisionSha256(),voice(context.input()),approved,plan,wire);
    }

    static void verifyDraft(Scope scope,Context context,Draft d) {
        require(d!=null&&d.request()!=null&&d.request().requestId()!=null&&sha(d.revisionSha256())
                &&d.revisionSha256().equals(digest(d)),"REVISION_DIGEST_MISMATCH");
        require(scope.packageId().equals(d.packageId())&&scope.episodeKey().equals(d.episodeKey())
                &&scope.sourceSha256().equals(d.sourceSha256())&&context.input().shotKey().equals(d.shotKey())
                &&chainSha256(scope).equals(d.predecessorChainSha256())&&voice(context.input()).equals(d.voice())
                &&Objects.equals(context.input().predecessorStateSha256(),d.predecessorStateSha256()),"REVISION_CONTEXT_DRIFT");
        require(d.ordinal()>=1&&d.ordinal()<=100&&d.spec().selectedPrototypeSha256()==null
                &&sha(d.previousPrototypeSha256())&&d.draftPlanSha256().equals(compile(d.spec(),context).fingerprint()),"REVISION_PLAN_DRIFT");
    }
    private static void checkContext(Scope scope,Context c) {
        Progress p=progress(scope);
        require(!scope.existingFilm()&&!scope.activeWork()&&!scope.legacyApproval()&&!p.complete(),"PRODUCTION_SCOPE_BLOCKED");
        require(c!=null&&c.spec()!=null&&c.input()!=null&&c.declaredAssets()!=null&&c.resolver()!=null
                &&scope.packageId().equals(c.packageId())&&scope.sourceSha256().equals(c.sourceSha256())
                &&scope.episodeKey().equals(c.input().episodeKey())&&Objects.equals(p.nextShot(),c.input().shotKey())
                &&chainSha256(scope).equals(c.chainSha256()),"STALE_PLANNING_CONTEXT");
        if(scope.locks().isEmpty())require(c.predecessor()==null&&c.input().predecessorStateSha256()==null,"UNEXPECTED_PREDECESSOR");
        else{
            var lock=scope.locks().getLast();var prior=c.predecessor();
            require(prior!=null&&lock.shotKey().equals(prior.shotKey())&&lock.renderId().equals(prior.renderId())
                    &&lock.videoSha256().equals(prior.videoSha256())
                    &&DeterministicScenePlanner.predecessorStateSha256(prior).equals(c.input().predecessorStateSha256()),"PREDECESSOR_LOCK_CONTEXT_DRIFT");
        }
    }
    private static Plan compile(SceneSpec spec,Context c) {
        var planner=new DeterministicScenePlanner();
        Plan p=c.predecessor()==null?planner.compile(spec,c.input(),c.resolver()):planner.compileContinued(spec,c.input(),c.resolver(),c.predecessor()).plan();
        // The recovered Execution 02 worker supports a narrower geometry/asset contract
        // than the generic planner. Reject unrenderable corrections before persistence.
        ScenePlanExecutionContract.verifyPlan(p);
        return p;
    }
    private static List<String> beats(Context c){return c.input().verifiedCues().stream().map(Cue::beatId).toList();}
    private static Voice voice(VerifiedInputs i){return new Voice(i.takeId(),i.revision(),i.narrationSha256(),i.audioSha256(),i.alignmentSha256());}
    private static SceneSpec withoutPrototype(SceneSpec s){return new SceneSpec(s.nodes(),s.flows(),null);}
    private static Draft withDigest(Draft d,String digest){return new Draft(d.packageId(),d.episodeKey(),d.shotKey(),d.sourceSha256(),d.ordinal(),
            d.parentRequestId(),d.parentRevisionSha256(),d.parentRenderId(),d.parentVideoSha256(),d.parentPlanSha256(),
            d.predecessorChainSha256(),d.predecessorStateSha256(),d.previousPrototypeSha256(),d.voice(),d.request(),d.spec(),d.draftPlanSha256(),digest);}
    static String digest(Draft d) {
        var q=d.request();var v=d.voice();var f=new ArrayList<>(List.of("mediaos.visual-revision.v1",d.packageId().toString(),d.episodeKey(),d.shotKey(),d.sourceSha256(),
                Integer.toString(d.ordinal()),Objects.toString(d.parentRequestId(),""),Objects.toString(d.parentRevisionSha256(),""),
                d.parentRenderId().toString(),d.parentVideoSha256(),d.parentPlanSha256(),d.predecessorChainSha256(),Objects.toString(d.predecessorStateSha256(),""),
                d.previousPrototypeSha256(),v.takeId().toString(),Integer.toString(v.scriptRevision()),v.narrationSha256(),v.audioSha256(),v.alignmentSha256(),
                q.requestId().toString(),q.expectedReviewSha256(),q.nodeId(),Integer.toString(q.centerX()),Integer.toString(q.top()),
                Integer.toString(q.width()),Integer.toString(q.height()),q.feedback(),d.draftPlanSha256(),Integer.toString(d.spec().nodes().size())));
        for(Node n:d.spec().nodes()) Collections.addAll(f,n.id(),n.assetKey(),n.label(),Integer.toString(n.centerX()),Integer.toString(n.top()),Integer.toString(n.width()),Integer.toString(n.height()),n.revealCue());
        f.add(Integer.toString(d.spec().flows().size()));for(Flow flow:d.spec().flows())Collections.addAll(f,flow.id(),flow.assetKey(),flow.from(),flow.to(),flow.cue());
        f.add(Objects.toString(d.spec().selectedPrototypeSha256(),""));
        return ScenePlanDirectorReviewPolicy.digest(f);
    }
    private static void require(boolean valid,String reason){if(!valid)throw new IllegalArgumentException(reason);}
}
