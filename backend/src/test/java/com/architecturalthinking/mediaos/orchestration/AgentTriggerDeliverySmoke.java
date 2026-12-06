package com.architecturalthinking.mediaos.orchestration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;
import static com.architecturalthinking.mediaos.orchestration.AgentTriggerDelivery.*;

/** Synthetic adapter only. No credentials, DB, network or real agent requests. */
public final class AgentTriggerDeliverySmoke {
    private static final Instant START=Instant.parse("2026-01-01T00:00:00Z");
    private static final String BASE="b".repeat(40),HEAD="c".repeat(40),HASH="a".repeat(64),PRIVATE="example/private",PUBLIC="example/public";
    private static final UUID ID=UUID.fromString("d85a51d1-ae8a-4cf5-bf09-d63ba10e7024");
    private static final AgentRequestIntent INTENT=new AgentRequestIntent(ID,Operation.GENERATE_CONCEPTS,
        new AgentRequestIntent.PrivateInput(PRIVATE,BASE,"requests/SYN.json",HEAD,HASH),PUBLIC,BASE);
    private static final Plan PLAN=new Plan(ID,ID,INTENT.operation(),1,HASH,BASE,BASE,BASE,
        new Target(PRIVATE,"test/synthetic","results/SYN.json"),START.plusSeconds(60));
    private static final Task READY=preflightPassed(receive(PLAN,START),0,START);
    private static final Task CLAIM=claimDispatch(READY,1,START,Duration.ofSeconds(10));
    private static final PublicRequest REQUEST=new PublicRequest(PUBLIC,BASE,INTENT.publicBranch(),INTENT.publicPath(),INTENT.publicTitle(),new String(INTENT.publicMarker(),StandardCharsets.UTF_8));
    private enum WriteMode { SUCCESS, TIMEOUT_AFTER, TIMEOUT_BEFORE, PARTIAL }
    private static final class Fake implements Port {
        final AtomicInteger reads=new AtomicInteger(),writes=new AtomicInteger();
        final AtomicReference<Observation> value=new AtomicReference<>(absent());
        volatile WriteMode mode=WriteMode.SUCCESS;
        volatile boolean failLookup;
        @Override public Observation inspect(PublicRequest r)throws IOException{
            equal(REQUEST,r);reads.incrementAndGet();if(failLookup)throw new IOException("synthetic");return value.get();
        }
        @Override public void createDraft(PublicRequest r)throws IOException{
            equal(REQUEST,r);writes.incrementAndGet();
            switch(mode){
                case SUCCESS -> value.set(found(pull("exact")));
                case TIMEOUT_AFTER -> {value.set(found(pull("exact")));throw new IOException("synthetic timeout");}
                case TIMEOUT_BEFORE -> throw new IOException("synthetic timeout");
                case PARTIAL -> {value.set(new Observation(true,BASE,HEAD,List.of()));throw new IOException("synthetic partial write");}
            }
        }
    }
    private static final class Permit implements PermitGate {
        final AtomicBoolean consumed=new AtomicBoolean();
        @Override public boolean consume(Task claim,AgentRequestIntent intent){equal(CLAIM,claim);equal(INTENT,intent);return consumed.compareAndSet(false,true);}
    }
    private static AgentTriggerDelivery delivery(Fake f,PermitGate g){return new AgentTriggerDelivery(PUBLIC,PRIVATE,Clock.fixed(START,ZoneOffset.UTC),f,g);}
    private static Observation absent(){return new Observation(true,BASE,null,List.of());}
    private static Observation found(Pull p){return new Observation(true,BASE,HEAD,List.of(p));}
    private static Pull pull(String defect){
        byte[] marker=INTENT.publicMarker();if(defect.equals("marker"))marker[0]='[';
        return new Pull(defect.equals("number")?0:42,defect.equals("baseRepo")?"other/public":PUBLIC,
            defect.equals("fork")?"other/public":PUBLIC,defect.equals("baseRef")?"other":"main",
            defect.equals("baseCommit")?HEAD:BASE,defect.equals("headRef")?"wrong":REQUEST.branch(),
            defect.equals("headCommit")?BASE:HEAD,defect.equals("parents")?List.of(BASE,HEAD):List.of(BASE),
            defect.equals("title")?"wrong":REQUEST.title(),defect.equals("body")?"unexpected":"",
            !defect.equals("closed"),!defect.equals("notDraft"),defect.equals("merged"),
            defect.equals("extraFile")?List.of(new Change(REQUEST.path(),"added"),new Change("README.md","modified")):
                List.of(new Change(REQUEST.path(),defect.equals("status")?"modified":"added")),
            defect.equals("blob")?BASE:gitBlob(marker),marker);
    }
    private static String gitBlob(byte[] bytes){
        try{var d=MessageDigest.getInstance("SHA-1");d.update(("blob "+bytes.length+"\0").getBytes(StandardCharsets.US_ASCII));return HexFormat.of().formatHex(d.digest(bytes));}
        catch(Exception e){throw new AssertionError(e);}
    }
    private static void equal(Object expected,Object actual){if(!expected.equals(actual))throw new AssertionError("Expected "+expected+", actual "+actual);}
    private static void check(Decision d,Outcome o,Reason r){equal(o,d.outcome());equal(r,d.reason());if(o!=Outcome.TRIGGER_VERIFIED&&d.receipt()!=null)throw new AssertionError("Unexpected receipt");}
    private static int passed;
    private static void pass(String name){passed++;System.out.println("PASS "+name);}
    public static void main(String[] args)throws Exception {
        Fake f=new Fake();Permit p=new Permit();var d=delivery(f,p);
        var result=d.deliverOnce(CLAIM,INTENT);check(result,Outcome.TRIGGER_VERIFIED,Reason.EXACT_TRIGGER);equal(42L,result.receipt().pullNumber());equal(1,f.writes.get());equal(2,f.reads.get());pass("fresh create and independent readback");
        check(d.deliverOnce(CLAIM,INTENT),Outcome.TRIGGER_VERIFIED,Reason.EXACT_TRIGGER);equal(1,f.writes.get());pass("exact sequential replay does not write");
        f=new Fake();f.mode=WriteMode.TIMEOUT_AFTER;d=delivery(f,new Permit());check(d.deliverOnce(CLAIM,INTENT),Outcome.TRIGGER_VERIFIED,Reason.EXACT_TRIGGER);equal(1,f.writes.get());pass("timeout after write reconciles exact trigger");
        f=new Fake();f.mode=WriteMode.TIMEOUT_BEFORE;d=delivery(f,new Permit());check(d.deliverOnce(CLAIM,INTENT),Outcome.UNKNOWN,Reason.ABSENT);check(d.deliverOnce(CLAIM,INTENT),Outcome.NO_WRITE,Reason.PERMIT_UNAVAILABLE);equal(1,f.writes.get());pass("timeout and absence never authorize retry");
        f=new Fake();f.mode=WriteMode.PARTIAL;d=delivery(f,new Permit());check(d.deliverOnce(CLAIM,INTENT),Outcome.UNKNOWN,Reason.PARTIAL);check(d.reconcile(INTENT),Outcome.UNKNOWN,Reason.PARTIAL);equal(1,f.writes.get());pass("partial branch remains unknown");
        f=new Fake();f.failLookup=true;d=delivery(f,new Permit());check(d.deliverOnce(CLAIM,INTENT),Outcome.UNKNOWN,Reason.LOOKUP_FAILED);equal(0,f.writes.get());pass("read failure never interpreted as absence");
        f=new Fake();f.value.set(new Observation(false,BASE,null,List.of()));d=delivery(f,new Permit());check(d.deliverOnce(CLAIM,INTENT),Outcome.UNKNOWN,Reason.INCOMPLETE);equal(0,f.writes.get());pass("incomplete pagination blocks write");
        f=new Fake();f.value.set(new Observation(true,HEAD,null,List.of()));d=delivery(f,new Permit());check(d.deliverOnce(CLAIM,INTENT),Outcome.CONFLICT,Reason.BASE_MOVED);equal(0,f.writes.get());pass("base drift blocks write");
        f=new Fake();f.value.set(new Observation(true,BASE,HEAD,List.of(pull("exact"),pull("exact"))));d=delivery(f,new Permit());check(d.deliverOnce(CLAIM,INTENT),Outcome.CONFLICT,Reason.IDENTITY_CONFLICT);equal(0,f.writes.get());pass("duplicate pull requests block");
        for(String defect:List.of("number","baseRepo","fork","baseRef","baseCommit","headRef","headCommit","parents","title","body","closed","notDraft","merged","extraFile","status","marker","blob")){
            f=new Fake();f.value.set(found(pull(defect)));d=delivery(f,new Permit());check(d.deliverOnce(CLAIM,INTENT),Outcome.CONFLICT,Reason.IDENTITY_CONFLICT);equal(0,f.writes.get());pass("reject mismatched "+defect);
        }
        f=new Fake();f.value.set(new Observation(true,BASE,BASE,List.of(pull("exact"))));d=delivery(f,new Permit());check(d.reconcile(INTENT),Outcome.CONFLICT,Reason.IDENTITY_CONFLICT);equal(0,f.writes.get());pass("branch head mismatch");
        f=new Fake();d=delivery(f,(t,i)->false);check(d.deliverOnce(CLAIM,INTENT),Outcome.NO_WRITE,Reason.PERMIT_UNAVAILABLE);equal(0,f.writes.get());pass("permit refusal blocks write");
        f=new Fake();d=delivery(f,(t,i)->{throw new IOException("unknown gate commit");});check(d.deliverOnce(CLAIM,INTENT),Outcome.UNKNOWN,Reason.PERMIT_UNAVAILABLE);equal(0,f.writes.get());pass("ambiguous permit consumption blocks write");
        f=new Fake();d=delivery(f,new Permit());check(d.deliverOnce(READY,INTENT),Outcome.NO_WRITE,Reason.NOT_ELIGIBLE);equal(0,f.reads.get());equal(0,f.writes.get());pass("preflight alone is not a dispatch claim");
        f=new Fake();d=new AgentTriggerDelivery(PUBLIC,PRIVATE,Clock.fixed(START.plusSeconds(10),ZoneOffset.UTC),f,new Permit());check(d.deliverOnce(CLAIM,INTENT),Outcome.NO_WRITE,Reason.NOT_ELIGIBLE);equal(0,f.writes.get());pass("expired lease blocks write");
        f=new Fake();d=new AgentTriggerDelivery("other/public",PRIVATE,Clock.fixed(START,ZoneOffset.UTC),f,new Permit());check(d.deliverOnce(CLAIM,INTENT),Outcome.NO_WRITE,Reason.NOT_ELIGIBLE);equal(0,f.reads.get());pass("repository allowlist enforced");
        f=new Fake();d=delivery(f,new Permit());check(d.reconcile(INTENT),Outcome.UNKNOWN,Reason.ABSENT);equal(0,f.writes.get());pass("reconciliation absent is never failure or redispatch");
        f=new Fake();Pull exact=pull("exact");byte[] escaped=exact.marker();escaped[0]='[';f.value.set(found(exact));d=delivery(f,new Permit());check(d.reconcile(INTENT),Outcome.TRIGGER_VERIFIED,Reason.EXACT_TRIGGER);pass("observed marker bytes defensively copied");
        Fake racing=new Fake();var concurrent=delivery(racing,new Permit());var start=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(8)){
            var jobs=new java.util.ArrayList<Future<Decision>>();for(int i=0;i<32;i++)jobs.add(pool.submit(()->{start.await();return concurrent.deliverOnce(CLAIM,INTENT);}));
            start.countDown();for(var job:jobs){var x=job.get(5,TimeUnit.SECONDS);if(x.outcome()!=Outcome.TRIGGER_VERIFIED&&x.outcome()!=Outcome.NO_WRITE)throw new AssertionError(x);}
        }
        equal(1,racing.writes.get());pass("32 in-memory contenders with synthetic single-use permit: one create");
        System.out.println("TOTAL "+passed+"/"+passed);
    }
}
