package com.architecturalthinking.mediaos.workflow;

import java.math.BigDecimal;
import java.util.*;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;
import static com.architecturalthinking.mediaos.workflow.ScenePlanDirectorReviewPolicy.*;
import static com.architecturalthinking.mediaos.workflow.ScenePlanVisualRevision.*;

/** Uses the unmodified immutable GitHub planner/intake, with synthetic trusted inputs. */
public class ScenePlanVisualRevisionSmoke {
    private static final UUID P=UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID R1=UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID R2=UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID TAKE=UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final String A="a".repeat(64),B="b".repeat(64),C="c".repeat(64),D="d".repeat(64),E="e".repeat(64),F="f".repeat(64);
    private static final SceneSpec ORIGINAL=new SceneSpec(List.of(new Node("gateway","node","API Gateway",350,200,200,160,"gatewayCue"),
            new Node("service","node","Auth Service",900,200,200,160,"serviceCue"),
            new Node("data","node","Database",1500,200,200,160,"dataCue")),
            List.of(new Flow("route","arrow","gateway","service","routeCue"),new Flow("lookup","arrow","service","data","lookupCue")),A);
    private static final AssetResolver RESOLVER=key->new SourceAsset(key.equals("node")?"ATPrimaryNode":"ATFlowArrow",ScenePlanExecutionContract.BLOB,"DIRECTOR_LOCKED_REUSE_ONLY");
    private static int passed;
    static Scope scope(List<Lock> locks){return new Scope(P,"EP008",A,3,locks,false,false,false);}
    static Context ctx(Scope s,String shot,SceneSpec spec,String revision){return new Context(P,A,chainSha256(s),spec,
            new VerifiedInputs("EP008",shot,1,TAKE,B,C,D,E,shot.equals("SHOT01")?null:F,new BigDecimal("6"),List.of(
                    cue("gatewayCue",0,1),cue("serviceCue",1,2),cue("dataCue",2,3),cue("routeCue",3,4),cue("lookupCue",4,5))),
            Set.of("node","arrow"),RESOLVER,revision);}
    static Cue cue(String key,int a,int b){return new Cue(key,BigDecimal.valueOf(a),BigDecimal.valueOf(b));}
    static Review renderReview(Scope s,Context c,UUID render){var i=c.input();var plan=new DeterministicScenePlanner().compile(c.spec(),i,c.resolver());
        Media m=new Media(P,"EP008",A,i.shotKey(),render,"mediaos/media/video/v1/"+render+".mp4",B,1024,180,"a".repeat(40),TAKE,1,B,C,D);
        return review(s,m,new Proof(m,plan.fingerprint(),E,chainSha256(s)));}
    static Request request(Review r,int x,int width){return new Request(UUID.randomUUID(),r.reviewSha256(),"gateway",x,200,width,160,"Increase gateway visual width only.");}
    static PrototypeReceipt receipt(String binding,String selected){return new PrototypeReceipt(binding,new SceneSpecIntake.PrototypeSelection(List.of(selected,C,D),selected));}
    static void pass(String name,boolean check){if(!check)throw new AssertionError(name);passed++;System.out.println("PASS "+name);}
    static void reject(String name,Runnable r){try{r.run();throw new AssertionError("Expected rejection: "+name);}catch(IllegalArgumentException ex){pass(name,true);}}
    static boolean validateExecution(Plan plan){ScenePlanExecutionContract.verifyPlan(plan);return true;}
    public static void main(String[] args){
        Scope s=scope(List.of());Context c=ctx(s,"SHOT01",ORIGINAL,null);Review r=renderReview(s,c,R1);Request q=request(r,400,240);
        Draft d=revise(s,r,c,null,q);Plan before=new DeterministicScenePlanner().compile(ORIGINAL,c.input(),RESOLVER);
        Plan after=new DeterministicScenePlanner().compile(d.spec(),c.input(),RESOLVER);
        pass("target geometry changed",after.nodes().get(0).centerX()==400&&after.nodes().get(0).width()==240);
        pass("unrelated nodes unchanged",before.nodes().subList(1,3).equals(after.nodes().subList(1,3)));
        pass("attached flow geometry updated",before.flows().get(0).startX()!=after.flows().get(0).startX());
        pass("unrelated flow unchanged",before.flows().get(1).equals(after.flows().get(1)));
        pass("timing unchanged",before.durationInFrames()==after.durationInFrames()&&before.flows().get(0).startFrame()==after.flows().get(0).startFrame());
        pass("original unchanged",ORIGINAL.nodes().get(0).width()==200&&ORIGINAL.selectedPrototypeSha256().equals(A));
        pass("old prototype cleared",d.spec().selectedPrototypeSha256()==null);
        pass("deterministic revision digest",d.equals(revise(s,r,c,null,q)));
        pass("exact reviewed parent",d.parentRenderId().equals(R1)&&d.parentPlanSha256().equals(before.fingerprint()));
        pass("voice identity unchanged",d.voice().takeId().equals(TAKE)&&d.voice().audioSha256().equals(C)&&d.voice().alignmentSha256().equals(D));
        reject("old render cannot lock after correction",()->reviewedPlan(s,r,c,d));
        reject("old render cannot create second revision",()->revise(s,r,c,d,q));
        reject("out-of-canvas geometry",()->revise(s,r,c,null,request(r,30,240)));
        reject("overlapping node geometry",()->revise(s,r,c,null,request(r,880,240)));
        reject("no-op correction",()->revise(s,r,c,null,request(r,350,200)));
        reject("stale review",()->revise(s,r,c,null,new Request(UUID.randomUUID(),B,"gateway",400,200,240,160,q.feedback())));
        reject("unknown node",()->revise(s,r,c,null,new Request(UUID.randomUUID(),r.reviewSha256(),"unknown",400,200,240,160,q.feedback())));
        reject("missing prototype approval",()->compileNext(s,c,d,null));
        reject("stale prototype approval",()->compileNext(s,c,d,receipt(A,B)));
        reject("reusing old selected prototype",()->compileNext(s,c,d,receipt(d.revisionSha256(),A)));
        reject("duplicate prototype candidates",()->compileNext(s,c,d,receipt(d.revisionSha256(),C)));
        AdmissionPlan admitted=compileNext(s,c,d,receipt(d.revisionSha256(),B));
        pass("revised scene uses new prototype",B.equals(admitted.spec().selectedPrototypeSha256()));
        pass("real revised plan compiled",admitted.plan().nodes().equals(after.nodes())&&admitted.plan().flows().equals(after.flows()));
        pass("final plan binds selected prototype",!admitted.plan().fingerprint().equals(d.draftPlanSha256()));
        pass("admission binds revision digest",admitted.revisionSha256().equals(d.revisionSha256()));
        Context rendered=ctx(s,"SHOT01",admitted.spec(),d.revisionSha256());Review rr=renderReview(s,rendered,R2);
        pass("latest revised render reviewable",reviewedPlan(s,rr,rendered,d).equals(admitted.plan()));
        Draft d2=revise(s,rr,rendered,d,request(rr,420,260));
        pass("revision increments with parent",d2.ordinal()==2&&d2.parentRequestId().equals(q.requestId())&&d2.parentRevisionSha256().equals(d.revisionSha256()));
        pass("second revision retains first history",d.ordinal()==1&&d2.parentRenderId().equals(R2));
        reject("previous revision no longer lockable",()->reviewedPlan(s,rr,rendered,d2));
        Context drift=new Context(P,A,chainSha256(s),ORIGINAL,new VerifiedInputs("EP008","SHOT01",2,TAKE,B,C,D,E,null,new BigDecimal("6"),c.input().verifiedCues()),c.declaredAssets(),RESOLVER,null);
        reject("changed voice revision blocks draft replay",()->compileNext(s,drift,d,receipt(d.revisionSha256(),B)));
        Context changedAsset=new Context(P,A,chainSha256(s),ORIGINAL,c.input(),c.declaredAssets(),key->new SourceAsset(key.equals("node")?"ATPrimaryNode":"ATFlowArrow","b".repeat(40),"DIRECTOR_LOCKED_REUSE_ONLY"),null);
        reject("changed registry blob blocks draft replay",()->compileNext(s,changedAsset,d,receipt(d.revisionSha256(),B)));
        Scope s2=scope(List.of(new Lock("SHOT01",R1,B)));Context c2=ctx(s2,"SHOT02",ORIGINAL,null);
        Plan initial=new DeterministicScenePlanner().compile(ORIGINAL,c2.input(),RESOLVER);
        reject("arbitrary predecessor digest alone cannot admit SHOT02",()->compileNext(s2,c2,null,receipt(initial.fingerprint(),A)));
        Review second=renderReview(s2,c2,R2);
        reject("arbitrary predecessor digest alone cannot review or revise SHOT02",()->revise(s2,second,c2,null,request(second,410,220)));
        reject("cannot skip SHOT01",()->compileNext(s,c2,null,receipt(initial.fingerprint(),A)));
        reject("cannot revise locked SHOT01",()->revise(s2,r,c,null,q));
        Scope active=new Scope(P,"EP008",A,3,List.of(),false,true,false);
        reject("active shared work blocks",()->compileNext(active,c,d,receipt(d.revisionSha256(),B)));
        Scope film=new Scope(P,"EP008",A,3,List.of(),true,false,false);
        reject("existing film blocks",()->revise(film,r,c,null,q));
        reject("cannot replace original approved prototype",()->compileNext(s,c,null,receipt(before.fingerprint(),B)));
        pass("original plan admission unchanged",compileNext(s,c,null,receipt(before.fingerprint(),A)).plan().equals(before));
        reject("vertical displacement cannot produce unsupported diagonal flow",()->revise(s,r,c,null,
                new Request(UUID.randomUUID(),r.reviewSha256(),"gateway",400,250,240,160,q.feedback())));
        reject("height change cannot produce unsupported diagonal flow",()->revise(s,r,c,null,
                new Request(UUID.randomUUID(),r.reviewSha256(),"gateway",400,200,240,200,q.feedback())));
        Context wrongBlob=new Context(P,A,chainSha256(s),ORIGINAL,c.input(),c.declaredAssets(),
                key->new SourceAsset(key.equals("node")?"ATPrimaryNode":"ATFlowArrow","a".repeat(40),"DIRECTOR_LOCKED_REUSE_ONLY"),null);
        var wrongPlan=new DeterministicScenePlanner().compile(ORIGINAL,c.input(),wrongBlob.resolver());
        reject("original next plan with unsupported primitive cannot enter execution",()->compileNext(s,wrongBlob,null,receipt(wrongPlan.fingerprint(),A)));
        SceneSpec crossed=new SceneSpec(ORIGINAL.nodes(),List.of(new Flow("crossing","arrow","gateway","data","lookupCue")),A);
        Context crossedCtx=ctx(s,"SHOT01",crossed,null);
        var crossedPlan=new DeterministicScenePlanner().compile(crossed,crossedCtx.input(),RESOLVER);
        reject("original route through intermediate node rejected before admission",()->compileNext(s,crossedCtx,null,receipt(crossedPlan.fingerprint(),A)));
        pass("approved revision passes exact execution validator",validateExecution(admitted.plan()));
        System.out.println("TOTAL="+passed+" PASS; real planner and intake, synthetic evidence only");
    }
}
