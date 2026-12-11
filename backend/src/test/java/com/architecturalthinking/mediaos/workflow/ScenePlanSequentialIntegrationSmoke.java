package com.architecturalthinking.mediaos.workflow;

import java.util.*;
import static com.architecturalthinking.mediaos.workflow.ScenePlanDirectorReviewPolicy.*;
import static com.architecturalthinking.mediaos.workflow.ScenePlanVisualRevision.*;
import static com.architecturalthinking.mediaos.workflow.ScenePlanAdmissionHistory.*;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;

/** Synthetic contract tests, no Spring, DB, storage, worker or network operations. */
public class ScenePlanSequentialIntegrationSmoke {
    private static final UUID P=UUID.fromString("00000000-0000-0000-0000-000000000001"),R=UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final String A="a".repeat(64),B="b".repeat(64),C="c".repeat(64);
    private static int passed;
    static void pass(String name,boolean check){if(!check)throw new AssertionError(name);passed++;System.out.println("PASS "+name);}
    static void ok(String name,Runnable r){r.run();pass(name,true);}
    static void no(String name,Runnable r){try{r.run();throw new AssertionError("Expected rejection: "+name);}catch(IllegalArgumentException ex){pass(name,true);}}
    static Attempt attempt(String shot,UUID render,UUID request,String status,String revision,String video,boolean receipt){return new Attempt(shot,render,request,status,revision,video,receipt);}
    public static void main(String[] args){
        var s=ScenePlanVisualRevisionSmoke.scope(List.of());
        var spec=new SceneSpec(List.of(new Node("gateway","node","Gateway",350,200,200,160,"gatewayCue")),List.of(),A);
        var c=ScenePlanVisualRevisionSmoke.ctx(s,"SHOT01",spec,null);
        var review=ScenePlanVisualRevisionSmoke.renderReview(s,c,R);
        var request=ScenePlanVisualRevisionSmoke.request(review,400,240);
        var draft=revise(s,review,c,null,request);
        UUID first=UUID.randomUUID(),fresh=UUID.randomUUID();
        var original=attempt("SHOT01",R,first,"SUCCEEDED",null,B,true);
        ok("initial SHOT01 empty history",()->requireNext(s,"SHOT01",fresh,null,List.of()));
        no("initial duplicate",()->requireNext(s,"SHOT01",fresh,null,List.of(original)));
        ok("revision exact original parent",()->requireNext(s,"SHOT01",fresh,draft,List.of(original)));
        no("request replay",()->requireNext(s,"SHOT01",first,draft,List.of(original)));
        no("missing parent",()->requireNext(s,"SHOT01",fresh,draft,List.of()));
        no("parent video drift",()->requireNext(s,"SHOT01",fresh,draft,List.of(attempt("SHOT01",R,first,"SUCCEEDED",null,C,true))));
        no("failed render cannot silently retry",()->requireNext(s,"SHOT01",fresh,draft,List.of(attempt("SHOT01",R,first,"FAILED",null,B,true))));
        no("receipt missing",()->requireNext(s,"SHOT01",fresh,draft,List.of(attempt("SHOT01",R,first,"SUCCEEDED",null,B,false))));
        no("parent revision drift",()->requireNext(s,"SHOT01",fresh,draft,List.of(attempt("SHOT01",R,first,"SUCCEEDED",A,B,true))));
        no("duplicate render rows",()->requireNext(s,"SHOT01",fresh,draft,List.of(original,original)));
        no("already rendered revision",()->requireNext(s,"SHOT01",fresh,draft,List.of(attempt("SHOT01",R,first,"SUCCEEDED",draft.revisionSha256(),B,true))));
        no("future render history",()->requireNext(s,"SHOT01",fresh,null,List.of(attempt("SHOT02",UUID.randomUUID(),first,"SUCCEEDED",null,B,true))));
        var locked=ScenePlanVisualRevisionSmoke.scope(List.of(new Lock("SHOT01",R,B)));
        ok("generic SHOT02 selection with exact locked history",()->requireNext(locked,"SHOT02",fresh,null,List.of(original)));
        no("generic SHOT02 cannot skip predecessor receipt",()->requireNext(locked,"SHOT02",fresh,null,List.of()));
        no("generic predecessor wrong render",()->requireNext(locked,"SHOT02",fresh,null,List.of(attempt("SHOT01",UUID.randomUUID(),first,"SUCCEEDED",null,B,true))));
        no("locked shot cannot render again",()->requireNext(locked,"SHOT01",fresh,null,List.of(original)));
        no("cannot skip SHOT02",()->requireNext(locked,"SHOT03",fresh,null,List.of(original)));
        var active=new Scope(s.packageId(),s.episodeKey(),s.sourceSha256(),s.shotCount(),s.locks(),false,true,false);
        no("active work blocks",()->requireNext(active,"SHOT01",fresh,null,List.of()));
        var film=new Scope(s.packageId(),s.episodeKey(),s.sourceSha256(),s.shotCount(),s.locks(),true,false,false);
        no("existing film blocks",()->requireNext(film,"SHOT01",fresh,null,List.of()));
        var foreign=new Scope(UUID.randomUUID(),s.episodeKey(),s.sourceSha256(),s.shotCount(),List.of(),false,false,false);
        no("foreign draft blocks",()->requireNext(foreign,"SHOT01",fresh,draft,List.of(original)));
        String blob=ScenePlanExecutionContract.BLOB;
        NodePlan end=new NodePlan("gateway","ATPrimaryNode",blob,"Gateway",350,200,200,160,1,5);
        NodePlan begin=new NodePlan("gateway","ATPrimaryNode",blob,"Gateway",350,200,200,160,0,1);
        NodePlan later=new NodePlan("newNode","ATPrimaryNode",blob,"New",950,200,200,160,2,4);
        Plan prev=new Plan(10,List.of(end),List.of(),A), next=new Plan(10,List.of(begin,later),List.of(),B);
        var seam=ScenePlanBoundaryContinuity.inspect(prev,next);
        pass("exact static layout match",seam.status().equals("LAYOUT_MATCH_ONLY")&&sha(seam.layoutSha256()));
        pass("layout match is not authorization",!seam.canAdmit());
        pass("layout match deterministic",seam.equals(ScenePlanBoundaryContinuity.inspect(prev,next)));
        var delayed=new NodePlan("gateway","ATPrimaryNode",blob,"Gateway",350,200,200,160,1,2);
        pass("hidden initial node blocks",ScenePlanBoundaryContinuity.inspect(prev,new Plan(10,List.of(delayed),List.of(),B)).status().equals("BLOCKED"));
        var partial=new NodePlan("gateway","ATPrimaryNode",blob,"Gateway",350,200,200,160,0,2);
        pass("partial reveal blocks",ScenePlanBoundaryContinuity.inspect(prev,new Plan(10,List.of(partial),List.of(),B)).status().equals("BLOCKED"));
        var moved=new NodePlan("gateway","ATPrimaryNode",blob,"Gateway",360,200,200,160,0,1);
        pass("moved predecessor blocks",ScenePlanBoundaryContinuity.inspect(prev,new Plan(10,List.of(moved),List.of(),B)).status().equals("BLOCKED"));
        NodePlan end2=new NodePlan("service","ATPrimaryNode",blob,"Service",950,200,200,160,1,5);
        var flow=new FlowPlan("route","ATFlowArrow",blob,450,280,850,280,5,8);
        pass("existing flow cannot be implicitly carried",ScenePlanBoundaryContinuity.inspect(new Plan(10,List.of(end,end2),List.of(flow),C),next).blockers().contains("PREDECESSOR_FLOW_CARRY_NOT_SUPPORTED"));
        System.out.println("SEQUENTIAL_CONTRACT_PASS="+passed);
    }
}
