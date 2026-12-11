package com.architecturalthinking.mediaos.workflow;

import java.math.BigDecimal;
import java.util.*;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;

public final class DeterministicScenePlannerSmoke {
    private static final String H="a".repeat(64), H2="b".repeat(64);
    // Real component blob identity, synthetic approved status in this fixture; no runtime claim.
    private static final String BLOB="26e6af031e1413e44955d40bf6147d199e89a02c";
    private static final UUID TAKE=UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final DeterministicScenePlanner P=new DeterministicScenePlanner();
    private static final AssetResolver RESOLVE=key -> switch(key){
        case "NODE" -> new SourceAsset("ATPrimaryNode",BLOB,"DIRECTOR_LOCKED_REUSE_ONLY");
        case "FLOW" -> new SourceAsset("ATFlowArrow",BLOB,"DIRECTOR_LOCKED_REUSE_ONLY");
        case "CANDIDATE" -> new SourceAsset("ATPrimaryNode",BLOB,"EXISTING_REQUIRES_DIRECTOR_REVIEW");
        default -> null;
    };
    private static final List<Cue> CUES=List.of(cue("open","0.1","0.8"),cue("route","1.1","2.2"));
    private static final List<Node> NODES=List.of(new Node("client","NODE","Client",350,350,400,240,"open"),new Node("service","NODE","Service",1500,350,400,240,"open"));
    private static final List<Flow> FLOWS=List.of(new Flow("request","FLOW","client","service","route"));
    private static final SceneSpec SPEC=new SceneSpec(NODES,FLOWS,null);
    private static int passed;
    private static Cue cue(String id,String start,String end){return new Cue(id,new BigDecimal(start),new BigDecimal(end));}
    private static VerifiedInputs in(String ep,String shot,int rev,String audio,String pred,List<Cue> cues){return new VerifiedInputs(ep,shot,rev,TAKE,H,audio,H,H,pred,new BigDecimal("38.960"),cues);}
    private static final VerifiedInputs INPUT=in("EP900","SHOT01",1,H,null,CUES);
    private static void check(String name,boolean result){if(!result)throw new AssertionError(name);passed++;System.out.println("PASS "+name);}
    private static void rejects(String name,Runnable task){boolean failed=false;try{task.run();}catch(IllegalArgumentException ex){failed=true;}check(name,failed);}
    public static void main(String[] args){
        Plan plan=P.compile(SPEC,INPUT,RESOLVE);
        check("measured duration rounds to 1169 frames",plan.durationInFrames()==1169);
        check("deterministic equality and hash",plan.equals(P.compile(SPEC,INPUT,RESOLVE)));
        check("cue floor and ceiling",plan.nodes().getFirst().revealStart()==3&&plan.nodes().getFirst().revealEnd()==24);
        check("route starts after nodes visible",plan.flows().getFirst().startFrame()==33&&plan.flows().getFirst().endFrame()==66);
        check("route connects node boundaries",plan.flows().getFirst().startX()==550&&plan.flows().getFirst().endX()==1300);
        check("optional prototype changes plan identity",!plan.fingerprint().equals(P.compile(new SceneSpec(NODES,FLOWS,H2),INPUT,RESOLVE).fingerprint()));
        check("audio change invalidates plan",!plan.fingerprint().equals(P.compile(SPEC,in("EP900","SHOT01",1,H2,null,CUES),RESOLVE).fingerprint()));
        check("revision change invalidates plan",!plan.fingerprint().equals(P.compile(SPEC,in("EP900","SHOT01",2,H,null,CUES),RESOLVE).fingerprint()));
        rejects("protected episode",()->P.compile(SPEC,in("EP003","SHOT01",1,H,null,CUES),RESOLVE));
        rejects("missing predecessor",()->P.compile(SPEC,in("EP900","SHOT02",1,H,null,CUES),RESOLVE));
        rejects("duplicate cue",()->P.compile(SPEC,in("EP900","SHOT01",1,H,null,List.of(cue("open","0.1","0.8"),cue("open","1","2"))),RESOLVE));
        rejects("reversed cues",()->P.compile(SPEC,in("EP900","SHOT01",1,H,null,List.of(CUES.getLast(),CUES.getFirst())),RESOLVE));
        rejects("cue outside duration",()->P.compile(SPEC,in("EP900","SHOT01",1,H,null,List.of(cue("open","0.1","0.8"),cue("route","38","39"))),RESOLVE));
        rejects("unknown route endpoint",()->P.compile(new SceneSpec(NODES,List.of(new Flow("r","FLOW","client","missing","route")),null),INPUT,RESOLVE));
        rejects("flow before reveal completes",()->P.compile(new SceneSpec(NODES,List.of(new Flow("r","FLOW","client","service","open")),null),INPUT,RESOLVE));
        rejects("unknown asset",()->P.compile(new SceneSpec(List.of(new Node("x","MISSING","X",350,350,400,240,"open")),List.of(),null),INPUT,RESOLVE));
        rejects("review-only asset",()->P.compile(new SceneSpec(List.of(new Node("x","CANDIDATE","X",350,350,400,240,"open")),List.of(),null),INPUT,RESOLVE));
        rejects("off-canvas node",()->P.compile(new SceneSpec(List.of(new Node("x","NODE","X",10,350,400,240,"open")),List.of(),null),INPUT,RESOLVE));
        rejects("missing verified cue",()->P.compile(new SceneSpec(List.of(new Node("x","NODE","X",350,350,400,240,"missing")),List.of(),null),INPUT,RESOLVE));
        rejects("prototype URL injection",()->P.compile(new SceneSpec(NODES,FLOWS,"https://example.com/image.png"),INPUT,RESOLVE));
        check("immutable plan lists",immutable(plan.nodes()));
        System.out.println("RESULT: "+passed+" passed; 0 failed. Synthetic planner only.");
    }
    private static boolean immutable(List<?> list){try{list.clear();return false;}catch(UnsupportedOperationException ex){return true;}}
}
