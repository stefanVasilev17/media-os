package com.architecturalthinking.mediaos.workflow;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;

/** Synthetic, offline, cross-language fixture. No HTTP, DB, queue, voice or production authority. */
public final class ScenePlanContinuedExecutionSmoke {
    private static final String SHA="a".repeat(64),BLOB=ScenePlanExecutionContract.BLOB;
    private static final UUID TAKE=UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final AssetResolver RESOLVE=key->new SourceAsset(
            key.equals("SERVICE_NODE")?"ATPrimaryNode":"ATFlowArrow",BLOB,"DIRECTOR_LOCKED_REUSE_ONLY");
    private static final DeterministicScenePlanner PLANNER=new DeterministicScenePlanner();
    private static int passed=0;
    private static Cue cue(String key,String start,String end){return new Cue(key,new BigDecimal(start),new BigDecimal(end));}
    private static final List<Cue> FIRST_CUES=List.of(cue("open","0.1","0.8"),cue("route","1.1","3.0"));
    private static final List<Cue> LATER_CUES=List.of(cue("carry","0","0.1"),cue("carryFlow","0.12","0.18"),cue("appear","0.2","0.4"),cue("route","0.5","1.2"));
    private static Node node(String id,String label,int center,String cue){return new Node(id,"SERVICE_NODE",label,center,350,240,240,cue);}
    private static SceneSpec spec1(){return new SceneSpec(List.of(node("client","Client",270,"open"),node("service","Service",960,"open")),List.of(new Flow("request","FLOW_ARROW","client","service","route")),SHA);}
    private static SceneSpec later(){return new SceneSpec(List.of(node("client","Client",270,"carry"),node("service","Service",960,"carry"),node("database","Database",1630,"appear")),List.of(new Flow("request","FLOW_ARROW","client","service","carryFlow"),new Flow("query","FLOW_ARROW","service","database","route")),SHA);}
    private static VerifiedInputs inputs(String ep,String shot,String predecessor,List<Cue> cues){return new VerifiedInputs(ep,shot,1,TAKE,SHA,SHA,SHA,SHA,predecessor,new BigDecimal("3.0"),cues);}
    private static Predecessor predecessor(String shot,Plan plan,int phase,String json){return new Predecessor(shot,UUID.nameUUIDFromBytes(shot.getBytes(StandardCharsets.UTF_8)),SHA,"b".repeat(64),ScenePlanExecutionContract.digest(json.getBytes(StandardCharsets.UTF_8)),phase,plan);}
    private static ContinuedPlan compile(String shot,SceneSpec spec,Predecessor p){return PLANNER.compileContinued(spec,inputs("EP008",shot,predecessorStateSha256(p),LATER_CUES),RESOLVE,p);}
    private static void check(boolean yes,String label){if(!yes)throw new AssertionError(label);passed++;System.out.println("PASS "+label);}
    private static void rejects(Runnable r,String label){try{r.run();}catch(IllegalArgumentException e){check(true,label);return;}throw new AssertionError("accepted: "+label);}
    // Minimal fixture encoder for these Java records only, using known ASCII fixture values.
    private static String json(Object x){
        if(x==null)return "null";
        if(x instanceof String||x instanceof UUID){String s=x.toString();if(!s.matches("[ -~]+")||s.contains("\"")||s.contains("\\"))throw new AssertionError("fixture text");return "\""+s+"\"";}
        if(x instanceof Number||x instanceof Boolean)return x.toString();
        if(x instanceof List<?> list)return "["+String.join(",",list.stream().map(ScenePlanContinuedExecutionSmoke::json).toList())+"]";
        if(x.getClass().isRecord()){List<String> fields=new ArrayList<>();try{for(var c:x.getClass().getRecordComponents())fields.add(json(c.getName())+":"+json(c.getAccessor().invoke(x)));}catch(ReflectiveOperationException e){throw new AssertionError(e);}return "{"+String.join(",",fields)+"}";}
        throw new AssertionError("unsupported fixture type");
    }
    private record RenderProps(String scope,String episodeKey,String shotKey,String scenePlanJson){}
    private record Fixture(String scope,List<RenderProps> shots){}
    public static void main(String[] args)throws Exception{
        Plan first=PLANNER.compile(spec1(),inputs("EP008","SHOT01",null,FIRST_CUES),RESOLVE);
        ScenePlanExecutionContract.verifyPlan(first);
        check(first.durationInFrames()==90&&first.flows().getFirst().endFrame()==90,"SHOT01 uses original voice windows");
        Predecessor p1=predecessor("SHOT01",first,0,json(first));
        ContinuedPlan second=compile("SHOT02",later(),p1);
        check(second.plan().nodes().getFirst().revealStart()==0&&second.plan().nodes().getFirst().revealEnd()==1,"carried node appears fully at frame zero");
        check(second.plan().flows().getFirst().startFrame()==1&&second.plan().flows().getFirst().endFrame()==2,"carried flow canonical timing");
        check(second.plan().nodes().getLast().revealStart()==6&&second.plan().nodes().getLast().revealEnd()==12,"new node uses current voice cue");
        check(second.plan().flows().getLast().startFrame()==15&&second.plan().flows().getLast().endFrame()==36,"new flow uses current voice cue");
        Predecessor p2=predecessor("SHOT02",second.plan(),89,json(second));
        ContinuedPlan third=compile("SHOT03",later(),p2);
        check(third.plan().nodes().stream().allMatch(n->n.revealStart()==0&&n.revealEnd()==1)&&third.plan().flows().stream().allMatch(f->f.startFrame()==1&&f.endFrame()==2),"third shot carries entire previous world");
        check(second.equals(compile("SHOT02",later(),p1)),"deterministic continued plan");
        check(second.predecessorStateSha256().equals(predecessorStateSha256(p1)),"exact predecessor state digest");
        rejects(()->compile("SHOT03",later(),p1),"cannot skip predecessor");
        rejects(()->PLANNER.compileContinued(later(),inputs("EP008","SHOT02","f".repeat(64),LATER_CUES),RESOLVE,p1),"reject stale predecessor digest");
        rejects(()->PLANNER.compileContinued(later(),inputs("EP007","SHOT02",predecessorStateSha256(p1),LATER_CUES),RESOLVE,p1),"protected EP007");
        rejects(()->PLANNER.compileContinued(later(),inputs("EP900","SHOT02",predecessorStateSha256(p1),LATER_CUES),RESOLVE,p1),"synthetic EP900 excluded from admitted wire");
        rejects(()->compile("SHOT02",later(),new Predecessor(p1.shotKey(),p1.renderId(),p1.videoSha256(),p1.reviewSha256(),p1.planWireSha256(),1,p1.plan())),"first predecessor phase must be zero");
        var moved=new SceneSpec(List.of(node("client","Client",280,"carry"),node("service","Service",960,"carry"),node("database","Database",1630,"appear")),later().flows(),SHA);
        rejects(()->compile("SHOT02",moved,p1),"reject moved locked node");
        var reordered=new SceneSpec(List.of(later().nodes().get(1),later().nodes().get(0),later().nodes().get(2)),later().flows(),SHA);
        rejects(()->compile("SHOT02",reordered,p1),"reject reordered locked nodes");
        var removed=new SceneSpec(later().nodes().subList(1,3),List.of(later().flows().getLast()),SHA);
        rejects(()->compile("SHOT02",removed,p1),"reject removed locked node/flow");
        var early=new SceneSpec(List.of(later().nodes().get(0),later().nodes().get(1),node("database","Database",1630,"carry")),later().flows(),SHA);
        rejects(()->compile("SHOT02",early,p1),"reject new element at seam");
        var changed=new ContinuedPlan(second.scope(),second.episodeKey(),second.shotKey(),second.plan(),second.predecessor(),"f".repeat(64));
        rejects(()->ScenePlanExecutionContract.verifyContinuedPlan(changed),"reject changed wire predecessor digest");
        var wrongPlan=new Plan(second.plan().durationInFrames(),moved.nodes().stream().map(n->new NodePlan(n.id(),"ATPrimaryNode",BLOB,n.label(),n.centerX(),n.top(),n.width(),n.height(),0,1)).toList(),List.of(),second.plan().fingerprint());
        rejects(()->ScenePlanExecutionContract.verifyContinuedPlan(new ContinuedPlan(second.scope(),second.episodeKey(),second.shotKey(),wrongPlan,p1,second.predecessorStateSha256())),"reject changed wire world");
        var last=compile("SHOT40",later(),predecessor("SHOT39",third.plan(),38*89,json(third)));
        check(last.shotKey().equals("SHOT40"),"compact predecessor wire supports SHOT40");
        check(json(last).length()<64000,"compact wire within existing plan byte limit");
        var altered=new Predecessor(p1.shotKey(),p1.renderId(),"c".repeat(64),p1.reviewSha256(),p1.planWireSha256(),0,p1.plan());
        check(!predecessorStateSha256(altered).equals(predecessorStateSha256(p1)),"predecessor video identity binds state digest");
        // Exercise the existing Director review/correction compiler with the actual V2 plan.
        // These are synthetic server-context fixtures, not independently verified DB/media receipts.
        UUID pkg=UUID.nameUUIDFromBytes("fixture-package".getBytes(StandardCharsets.UTF_8));
        UUID currentRender=UUID.nameUUIDFromBytes("fixture-second".getBytes(StandardCharsets.UTF_8));
        var scope=new ScenePlanDirectorReviewPolicy.Scope(pkg,"EP008",SHA,3,
                List.of(new ScenePlanDirectorReviewPolicy.Lock("SHOT01",p1.renderId(),p1.videoSha256())),false,false,false);
        String chain=ScenePlanDirectorReviewPolicy.chainSha256(scope);
        var in=inputs("EP008","SHOT02",predecessorStateSha256(p1),LATER_CUES);
        var ctx=new ScenePlanVisualRevision.Context(pkg,SHA,chain,later(),in,Set.of("SERVICE_NODE","FLOW_ARROW"),RESOLVE,null,p1);
        var media=new ScenePlanDirectorReviewPolicy.Media(pkg,"EP008",SHA,"SHOT02",currentRender,
                "mediaos/media/video/v1/"+currentRender+".mp4",SHA,1024,90,"a".repeat(40),TAKE,1,SHA,SHA,SHA);
        var review=ScenePlanDirectorReviewPolicy.review(scope,media,new ScenePlanDirectorReviewPolicy.Proof(media,second.plan().fingerprint(),SHA,chain));
        check(ScenePlanVisualRevision.reviewedPlan(scope,review,ctx,null).equals(second.plan()),"existing Director review recompiles exact V2 plan");
        var fix=new ScenePlanVisualRevision.Request(UUID.nameUUIDFromBytes("fixture-fix".getBytes(StandardCharsets.UTF_8)),review.reviewSha256(),"database",1650,350,240,240,"Move the new database node only.");
        var draft=ScenePlanVisualRevision.revise(scope,review,ctx,null,fix);
        check(draft.predecessorStateSha256().equals(second.predecessorStateSha256())&&draft.spec().selectedPrototypeSha256()==null,"V2 correction binds prior state and clears stale prototype");
        var selection=new SceneSpecIntake.PrototypeSelection(List.of("b".repeat(64),"c".repeat(64),"d".repeat(64)),"b".repeat(64));
        var revised=ScenePlanVisualRevision.compileNext(scope,ctx,draft,new ScenePlanVisualRevision.PrototypeReceipt(draft.revisionSha256(),selection));
        check(revised.continuedWire()!=null&&revised.continuedWire().predecessor().equals(p1)&&revised.plan().nodes().getLast().centerX()==1650,"revised admission plan retains exact predecessor wire");
        check(revised.plan().nodes().subList(0,2).equals(second.plan().nodes().subList(0,2))&&revised.plan().flows().getFirst().equals(second.plan().flows().getFirst()),"correction leaves locked geometry and flow unchanged");
        check(revised.plan().durationInFrames()==second.plan().durationInFrames()&&revised.voice().takeId().equals(TAKE),"correction retains voice timing and take");
        rejects(()->ScenePlanVisualRevision.revise(scope,review,ctx,null,new ScenePlanVisualRevision.Request(fix.requestId(),review.reviewSha256(),"client",280,350,240,240,"Move a locked predecessor node.")),"cannot correct inherited locked node");
        rejects(()->ScenePlanVisualRevision.reviewedPlan(scope,review,ctx,draft),"superseded render cannot lock");
        var digestOnly=new ScenePlanVisualRevision.Context(pkg,SHA,chain,later(),in,ctx.declaredAssets(),RESOLVE,null);
        rejects(()->ScenePlanVisualRevision.reviewedPlan(scope,review,digestOnly,null),"cannot review later SHOT from digest alone");
        var drift=new ScenePlanDirectorReviewPolicy.Scope(pkg,"EP008",SHA,3,List.of(new ScenePlanDirectorReviewPolicy.Lock("SHOT01",p1.renderId(),"c".repeat(64))),false,false,false);
        rejects(()->ScenePlanVisualRevision.compileNext(drift,ctx,draft,new ScenePlanVisualRevision.PrototypeReceipt(draft.revisionSha256(),selection)),"predecessor chain drift blocks revised admission");
        if(args.length!=1)throw new IllegalArgumentException("fixture output path required");
        // Encode nested JSON strings using a standard escape sequence (no production serialization).
        var wires=List.of(new String[]{"ADMITTED_SCENE_PLAN_V1","SHOT01",json(first)},new String[]{CONTINUITY_SCOPE,"SHOT02",json(second)},new String[]{CONTINUITY_SCOPE,"SHOT03",json(third)});
        List<String> encoded=new ArrayList<>();for(var wire:wires)encoded.add("{\"scope\":"+json(wire[0])+",\"episodeKey\":\"EP008\",\"shotKey\":"+json(wire[1])+",\"scenePlanJson\":\""+wire[2].replace("\\","\\\\").replace("\"","\\\"")+"\"}");
        Files.writeString(Path.of(args[0]),"{\"scope\":\"OFFLINE_SYNTHETIC_PRODUCTION_WIRE_TEST\",\"shots\":["+String.join(",",encoded)+"]}\n",StandardCharsets.UTF_8);
        System.out.println("NEW_JAVA_CHECKS="+passed);
    }
}
