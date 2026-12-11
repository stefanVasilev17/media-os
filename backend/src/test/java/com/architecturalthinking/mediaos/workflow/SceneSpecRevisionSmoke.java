package com.architecturalthinking.mediaos.workflow;

import java.math.BigDecimal;
import java.util.*;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;

/** Synthetic in-memory fixtures only; EP008 below is not an imported or actual episode. */
public final class SceneSpecRevisionSmoke {
    private static final UUID PACKAGE=UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID TAKE=UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID REQUEST=UUID.fromString("00000000-0000-4000-8000-000000000003");
    private static final String SOURCE="a".repeat(64), DEP="d".repeat(64);
    private static final ScenePlanPreview.Reference REF=new ScenePlanPreview.Reference("a".repeat(40),"b".repeat(64),DEP);
    private static final AssetResolver RESOLVE=key->switch(key) {
        case "ATPrimaryNode","ATFlowArrow"->new SourceAsset(key,"e".repeat(40),"DIRECTOR_LOCKED_REUSE_ONLY");
        default -> null;
    };
    private static final List<Cue> CUES=List.of(new Cue("B1",new BigDecimal("0.1"),new BigDecimal("0.8")),
            new Cue("B2",new BigDecimal("1.1"),new BigDecimal("2.2")));
    private static final SceneSpec ORIGINAL=new SceneSpec(List.of(
            new Node("client","ATPrimaryNode","Client",350,350,300,240,"B1"),
            new Node("gateway","ATPrimaryNode","Gateway",950,350,300,240,"B1"),
            new Node("service","ATPrimaryNode","Service",1550,350,300,240,"B1")),List.of(
            new Flow("request","ATFlowArrow","client","gateway","B2"),
            new Flow("forward","ATFlowArrow","gateway","service","B2")),"c".repeat(64));
    private static VerifiedInputs inputs(String ep,String shot,int rev,UUID take,String audio) {
        return new VerifiedInputs(ep,shot,rev,take,"1".repeat(64),audio,"3".repeat(64),DEP,
                "SHOT01".equals(shot)?null:"9".repeat(64),new BigDecimal("3.000"),CUES);
    }
    private static final VerifiedInputs INPUT=inputs("EP008","SHOT01",1,TAKE,"2".repeat(64));
    private static final ScenePlanPreview.Result BASE=ScenePlanPreview.prepare(PACKAGE,SOURCE,ORIGINAL,INPUT,REF,false,true,RESOLVE);
    private static SceneSpecRevision.Request req(String hash,String id,int x,int y,int w,int h,String note) {
        return new SceneSpecRevision.Request(REQUEST,hash,id,x,y,w,h,note);
    }
    private static final SceneSpecRevision.Request MOVE=req(BASE.previewSha256(),"client",400,400,320,240,"Move the client slightly down and right.");
    private static SceneSpecRevision.Result propose(SceneSpecRevision.Request r) {
        return run(PACKAGE,SOURCE,3,INPUT,BASE,false,false,r,RESOLVE);
    }
    private static SceneSpecRevision.Result run(UUID pkg,String source,int count,VerifiedInputs input,
          ScenePlanPreview.Result baseline,boolean locked,boolean active,SceneSpecRevision.Request r,AssetResolver resolver) {
        return SceneSpecRevision.propose(pkg,source,count,ORIGINAL,input,REF,baseline,locked,active,r,resolver);
    }
    private static int passed;
    private static void check(String name,boolean ok) {
        if(!ok)throw new AssertionError(name);passed++;System.out.println("PASS "+name);
    }
    private static boolean blocked(SceneSpecRevision.Result r,String reason) {
        return "BLOCKED".equals(r.status())&&r.draft()==null&&r.blockers().contains(reason)
                && !r.canApply()&&!r.canQueueRender()&&!r.canDispatchAi();
    }
    public static void main(String[] args) {
        passed=0;
        check("baseline computed", "PLAN_PREVIEW_ONLY".equals(BASE.status()));
        var result=propose(MOVE);var draft=result.draft();
        check("valid visual-only revision", "REVISION_DRAFT_ONLY".equals(result.status())&&draft!=null);
        check("exact parent identity", BASE.previewSha256().equals(draft.parentPreviewSha256()));
        check("deterministic complete draft", result.equals(propose(MOVE)));
        check("changed plan identity", !BASE.plan().fingerprint().equals(draft.plan().fingerprint()));
        check("one changed node", draft.impact().changedNodes().equals(List.of("client"))&&draft.impact().unchangedNodes()==2);
        check("incident flow only", draft.impact().changedFlows().equals(List.of("request"))&&draft.impact().unchangedFlows()==1);
        check("untouched node bytes logically identical", BASE.plan().nodes().subList(1,3).equals(draft.plan().nodes().subList(1,3)));
        check("untouched flow logically identical", BASE.plan().flows().get(1).equals(draft.plan().flows().get(1)));
        check("recomputed route endpoints", draft.plan().flows().getFirst().startX()==560&&draft.plan().flows().getFirst().startY()==520);
        check("exact voice frame count", draft.plan().durationInFrames()==90&&draft.plan().durationInFrames()==BASE.plan().durationInFrames());
        check("exact cue timing", draft.plan().nodes().getFirst().revealStart()==3&&draft.plan().nodes().getFirst().revealEnd()==24&&draft.plan().flows().getFirst().startFrame()==33&&draft.plan().flows().getFirst().endFrame()==66);
        check("original unchanged", ORIGINAL.nodes().getFirst().centerX()==350&&ORIGINAL.selectedPrototypeSha256().equals("c".repeat(64)));
        check("no inherited prototype approval", draft.sceneSpec().selectedPrototypeSha256()==null&&result.blockers().contains("NEW_PROTOTYPE_IMAGES_AND_DIRECTOR_SELECTION_REQUIRED"));
        check("later continuity review only", draft.impact().laterShotsForContinuityReview().equals(List.of("SHOT02","SHOT03"))&&draft.impact().assemblyReviewRequired());
        check("cannot apply queue or dispatch", !result.canApply()&&!result.canQueueRender()&&!result.canDispatchAi());
        check("stale baseline",blocked(propose(req("0".repeat(64),"client",400,400,320,240,MOVE.feedback())),"STALE_OR_INVALID_BASE_PREVIEW"));
        check("different package",blocked(run(UUID.randomUUID(),SOURCE,3,INPUT,BASE,false,false,MOVE,RESOLVE),"BASE_PREVIEW_CONTEXT_MISMATCH"));
        check("different source",blocked(run(PACKAGE,"9".repeat(64),3,INPUT,BASE,false,false,MOVE,RESOLVE),"BASE_PREVIEW_CONTEXT_MISMATCH"));
        check("different voice take",blocked(run(PACKAGE,SOURCE,3,inputs("EP008","SHOT01",1,UUID.randomUUID(),INPUT.audioSha256()),BASE,false,false,MOVE,RESOLVE),"BASE_PREVIEW_CONTEXT_MISMATCH"));
        check("different narration revision",blocked(run(PACKAGE,SOURCE,3,inputs("EP008","SHOT01",2,TAKE,INPUT.audioSha256()),BASE,false,false,MOVE,RESOLVE),"BASE_PREVIEW_CONTEXT_MISMATCH"));
        check("different audio bytes identity",blocked(run(PACKAGE,SOURCE,3,inputs("EP008","SHOT01",1,TAKE,"9".repeat(64)),BASE,false,false,MOVE,RESOLVE),"BASE_PREVIEW_CONTEXT_MISMATCH"));
        check("downstream lock",blocked(run(PACKAGE,SOURCE,3,INPUT,BASE,true,false,MOVE,RESOLVE),"PROTECTED_DOWNSTREAM_LOCK_OR_APPROVAL"));
        check("active render",blocked(run(PACKAGE,SOURCE,3,INPUT,BASE,false,true,MOVE,RESOLVE),"ACTIVE_SHARED_RENDER_WORK"));
        check("protected episodes and EP900",List.of("EP001","EP002","EP003","EP004","EP005","EP006","EP007","EP900").stream().allMatch(ep->blocked(run(PACKAGE,SOURCE,3,inputs(ep,"SHOT01",1,TAKE,INPUT.audioSha256()),BASE,false,false,MOVE,RESOLVE),"PROTECTED_OR_SYNTHETIC_EPISODE")));
        check("later shot without continuity",blocked(run(PACKAGE,SOURCE,3,inputs("EP008","SHOT02",1,TAKE,INPUT.audioSha256()),BASE,false,false,MOVE,RESOLVE),"PREDECESSOR_CONTINUITY_OR_INVENTORY_NOT_VERIFIED"));
        check("invalid count",blocked(run(PACKAGE,SOURCE,41,INPUT,BASE,false,false,MOVE,RESOLVE),"PREDECESSOR_CONTINUITY_OR_INVENTORY_NOT_VERIFIED"));
        check("missing request",blocked(propose(null),"INVALID_SCOPED_REVISION_REQUEST"));
        check("short feedback",blocked(propose(req(BASE.previewSha256(),"client",400,400,320,240,"short")),"INVALID_SCOPED_REVISION_REQUEST"));
        check("oversize feedback",blocked(propose(req(BASE.previewSha256(),"client",400,400,320,240,"a".repeat(4001))),"INVALID_SCOPED_REVISION_REQUEST"));
        check("unknown node",blocked(propose(req(BASE.previewSha256(),"missing",400,400,320,240,MOVE.feedback())),"UNKNOWN_REVISION_NODE"));
        check("no-op",blocked(propose(req(BASE.previewSha256(),"client",350,350,300,240,MOVE.feedback())),"NO_VISUAL_CHANGE"));
        check("outside canvas",blocked(propose(req(BASE.previewSha256(),"client",1,400,320,240,MOVE.feedback())),"INVALID_OR_UNSUPPORTED_REVISED_GEOMETRY"));
        check("node collision",blocked(propose(req(BASE.previewSha256(),"client",950,350,320,240,MOVE.feedback())),"INVALID_OR_UNSUPPORTED_REVISED_GEOMETRY"));
        check("route reversal",blocked(propose(req(BASE.previewSha256(),"client",1350,700,320,240,MOVE.feedback())),"INVALID_OR_UNSUPPORTED_REVISED_GEOMETRY"));
        check("unknown asset source",blocked(run(PACKAGE,SOURCE,3,INPUT,BASE,false,false,MOVE,key->null),"BASE_PREVIEW_CONTEXT_MISMATCH"));
        var calls=new int[]{0};
        AssetResolver drift=key->{calls[0]++;return new SourceAsset(key,(calls[0]>5?"f":"e").repeat(40),"DIRECTOR_LOCKED_REUSE_ONLY");};
        check("asset drift between compilations",blocked(run(PACKAGE,SOURCE,3,INPUT,BASE,false,false,MOVE,drift),"REVISION_CHANGED_COMPONENT_OR_TIMING"));
        check("feedback bound into draft identity",!draft.draftSha256().equals(propose(req(BASE.previewSha256(),"client",400,400,320,240,"Move the client for a clearer composition.")).draft().draftSha256()));
        check("single shot has no later continuity candidates",run(PACKAGE,SOURCE,1,INPUT,BASE,false,false,MOVE,RESOLVE).draft().impact().laterShotsForContinuityReview().isEmpty());
        System.out.println("TOTAL="+passed+" PASS="+passed+" FAIL=0");
    }
}
