package com.architecturalthinking.mediaos.workflow;

import java.math.BigDecimal;
import java.util.*;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;

/** New targeted tests for the actual read-only preview and assembly boundary entry points.
 * Synthetic inputs only; no database, private object or HTTP assertion. */
public final class ScenePlanNextPreviewSmoke {
    private static final String SHA="a".repeat(64), BLOB=ScenePlanExecutionContract.BLOB;
    private static final UUID PACKAGE=UUID.fromString("00000000-0000-4000-8000-000000000101"), TAKE=UUID.fromString("00000000-0000-4000-8000-000000000102");
    private static final ScenePlanPreview.Reference REF=new ScenePlanPreview.Reference(ScenePlanExecutionContract.REFERENCE,SHA,SHA);
    private static final AssetResolver RESOLVE=key->new SourceAsset(key.equals("SERVICE_NODE")?"ATPrimaryNode":"ATFlowArrow",BLOB,"DIRECTOR_LOCKED_REUSE_ONLY");
    private static int passed;
    private static Node node(String id,String label,int center,String cue){return new Node(id,"SERVICE_NODE",label,center,350,240,240,cue);}
    private static Cue cue(String key,String start,String end){return new Cue(key,new BigDecimal(start),new BigDecimal(end));}
    private static final List<Cue> FIRST_CUES=List.of(cue("open","0.1","0.8"),cue("route","1.1","3.0"));
    private static final List<Cue> LATER_CUES=List.of(cue("carry","0","0.1"),cue("carryFlow","0.12","0.18"),cue("appear","0.2","0.4"),cue("route","0.5","1.2"));
    private static VerifiedInputs inputs(String ep,String shot,String predecessor,List<Cue> cues){return new VerifiedInputs(ep,shot,1,TAKE,SHA,SHA,SHA,SHA,predecessor,new BigDecimal("3.0"),cues);}
    private static SceneSpec first(){return new SceneSpec(List.of(node("client","Client",270,"open"),node("service","Service",960,"open")),List.of(new Flow("request","FLOW_ARROW","client","service","route")),SHA);}
    private static SceneSpec next(){return new SceneSpec(List.of(node("client","Client",270,"carry"),node("service","Service",960,"carry"),node("database","Database",1630,"appear")),List.of(new Flow("request","FLOW_ARROW","client","service","carryFlow"),new Flow("query","FLOW_ARROW","service","database","route")),SHA);}
    private static void check(boolean yes,String label){if(!yes)throw new AssertionError(label);passed++;System.out.println("PASS "+label);}
    private static boolean blocked(ScenePlanPreview.Result x){return "BLOCKED".equals(x.status())&&x.plan()==null&&!x.canQueueRender()&&!x.canDispatchAi();}
    public static void main(String[] args){
        passed=0;
        var firstInput=inputs("EP008","SHOT01",null,FIRST_CUES);
        var v1=ScenePlanPreview.prepare(PACKAGE,SHA,first(),firstInput,REF,false,true,RESOLVE);
        check("PLAN_PREVIEW_ONLY".equals(v1.status())&&!v1.canQueueRender(),"existing first-shot preview contract");
        check(v1.previewSha256().equals(ScenePlanPreview.sha256("mediaos.scene-preview.v1|"+PACKAGE+"|"+SHA+"|"+REF.commit()+"|"+SHA+"|"+SHA+"|"+v1.plan().fingerprint())),"existing V1 fingerprint domain unchanged");
        var prior=new Predecessor("SHOT01",UUID.fromString("00000000-0000-4000-8000-000000000103"),SHA,"b".repeat(64),"c".repeat(64),0,v1.plan());
        var laterInput=inputs("EP008","SHOT02",predecessorStateSha256(prior),LATER_CUES);
        check(blocked(ScenePlanPreview.prepare(PACKAGE,SHA,next(),laterInput,REF,false,true,RESOLVE)),"legacy public preview cannot authorize later SHOT from digest");
        var v2=ScenePlanPreview.prepare(PACKAGE,SHA,next(),laterInput,REF,false,true,RESOLVE,prior);
        var wire=new DeterministicScenePlanner().compileContinued(next(),laterInput,RESOLVE,prior);
        check("PLAN_PREVIEW_ONLY".equals(v2.status())&&v2.plan().equals(wire.plan())&&!v2.canQueueRender()&&!v2.canDispatchAi(),"internal preview compiles exact V2 plan without CPU authority");
        check(v2.previewSha256().equals(ScenePlanPreview.sha256("mediaos.scene-preview.v2|"+PACKAGE+"|"+SHA+"|"+REF.commit()+"|"+SHA+"|"+SHA+"|"+wire.plan().fingerprint())),"V2 fingerprint binds the continued plan with separate domain");
        check(blocked(ScenePlanPreview.prepare(PACKAGE,SHA,next(),laterInput,REF,true,true,RESOLVE,prior)),"locked target is blocked");
        check(blocked(ScenePlanPreview.prepare(PACKAGE,SHA,next(),laterInput,REF,false,false,RESOLVE,prior)),"missing current voice receipt blocks preview");
        check(blocked(ScenePlanPreview.prepare(PACKAGE,SHA,next(),inputs("EP008","SHOT02","f".repeat(64),LATER_CUES),REF,false,true,RESOLVE,prior)),"stale predecessor digest blocks preview");
        check(blocked(ScenePlanPreview.prepare(PACKAGE,SHA,next(),inputs("EP008","SHOT03",predecessorStateSha256(prior),LATER_CUES),REF,false,true,RESOLVE,prior)),"skipped predecessor blocks preview");
        check(blocked(ScenePlanPreview.prepare(PACKAGE,SHA,next(),inputs("EP900","SHOT02",predecessorStateSha256(prior),LATER_CUES),REF,false,true,RESOLVE,prior)),"synthetic episode excluded from continued preview");
        check(blocked(ScenePlanPreview.prepare(PACKAGE,SHA,next(),inputs("EP007","SHOT02",predecessorStateSha256(prior),LATER_CUES),REF,false,true,RESOLVE,prior)),"protected episode blocked");
        check(blocked(ScenePlanPreview.prepare(PACKAGE,SHA,next(),laterInput,new ScenePlanPreview.Reference(REF.commit(),SHA,"f".repeat(64)),false,true,RESOLVE,prior)),"reference dependency drift blocks preview");
        var changed=new Predecessor(prior.shotKey(),prior.renderId(),"d".repeat(64),prior.reviewSha256(),prior.planWireSha256(),0,prior.plan());
        var changedInput=inputs("EP008","SHOT02",predecessorStateSha256(changed),LATER_CUES);
        var changedPreview=ScenePlanPreview.prepare(PACKAGE,SHA,next(),changedInput,REF,false,true,RESOLVE,changed);
        check(changedPreview.plan()!=null&&!v2.previewSha256().equals(changedPreview.previewSha256()),"exact prior video identity changes preview fingerprint");
        var oldBoundary=ScenePlanBoundaryContinuity.inspect(prior.plan(),wire.plan());
        check("BLOCKED".equals(oldBoundary.status()),"legacy boundary still rejects unsupported carried flow");
        var seam=ScenePlanBoundaryContinuity.inspect(wire);
        check("V2_STATE_MATCH_ONLY".equals(seam.status())&&!seam.canAdmit()&&seam.layoutSha256()!=null&&seam.blockers().contains("DECODED_PIXEL_SEAM_AND_DIRECTOR_CONTINUITY_REVIEW_REQUIRED"),"V2 assembly boundary validates state but never authorizes pixels or assembly");
        var invalid=new ContinuedPlan(wire.scope(),wire.episodeKey(),wire.shotKey(),wire.plan(),wire.predecessor(),"f".repeat(64));
        check("BLOCKED".equals(ScenePlanBoundaryContinuity.inspect(invalid).status())&&!ScenePlanBoundaryContinuity.inspect(invalid).canAdmit(),"assembly rejects changed predecessor state");
        check("BLOCKED".equals(ScenePlanBoundaryContinuity.inspect((ContinuedPlan)null).status()),"missing assembly wire fails closed");
        System.out.println("NEW_PREVIEW_AND_BOUNDARY_CHECKS="+passed);
    }
}
