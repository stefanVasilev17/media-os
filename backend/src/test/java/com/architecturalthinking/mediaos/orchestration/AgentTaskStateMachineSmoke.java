package com.architecturalthinking.mediaos.orchestration;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;

/** JDK-only executable regression suite. No network, DB or real private data. */
public final class AgentTaskStateMachineSmoke {
    private static final Instant START=Instant.parse("2026-01-01T00:00:00Z");
    private static final Target TARGET=new Target("example/synthetic","test/synthetic","results/SYN.json");
    private static final String HASH="a".repeat(64), COMMIT="b".repeat(40), BLOB="c".repeat(40);
    private static Plan plan(Operation op) {
        return new Plan(UUID.randomUUID(),UUID.randomUUID(),op,1,HASH,COMMIT,COMMIT,COMMIT,TARGET,START.plusSeconds(60));
    }
    private static Task received(){return receive(plan(Operation.GENERATE_CONCEPTS),START);}
    private static Task ready(){return preflightPassed(received(),0,START);}
    private static Task claimed(){return claimDispatch(ready(),1,START,Duration.ofSeconds(10));}
    private static Task sent(){return dispatched(claimed(),2,2,START.plusSeconds(1));}
    private static Result result(Task t){return new Result(t.plan().requestId(),t.plan().operation(),t.plan().attempt(),t.fence(),TARGET,COMMIT,BLOB,HASH);}
    private static Task arrived(){Task t=sent();return receiveResult(t,3,START.plusSeconds(2),result(t));}
    private static Task unknown(){Task t=sent();return uncertain(t,3,2,START.plusSeconds(2),Failure.DISPATCH_UNCERTAIN);}
    private static void equal(Object expected,Object actual){if(!expected.equals(actual))throw new AssertionError("Unexpected value: "+actual);}
    private static void rejected(Runnable action){try{action.run();}catch(IllegalStateException expected){return;}throw new AssertionError("Expected rejection");}
    private record Case(String name,Runnable action){}
    public static void main(String[] args) throws Exception {
        Case[] cases={
            new Case("all four operation roles and revisions",()->{
                equal(Role.CONCEPT_ARCHITECT,Operation.GENERATE_CONCEPTS.role());equal(1,Operation.GENERATE_CONCEPTS.revision());
                equal(Role.QA_CONCEPT,Operation.REVIEW_CONCEPTS.role());equal(1,Operation.REVIEW_CONCEPTS.revision());
                equal(Role.CONCEPT_ARCHITECT,Operation.REVISE_CONCEPTS.role());equal(2,Operation.REVISE_CONCEPTS.revision());
                equal(Role.QA_CONCEPT,Operation.REEVALUATE_CONCEPTS.role());equal(2,Operation.REEVALUATE_CONCEPTS.revision());
            }),
            new Case("happy path exact result and validation",()->{Task t=arrived();Task v=contractValidated(t,4,START.plusSeconds(3),HASH);equal(Status.CONTRACT_VALIDATED,v.status());equal(5L,v.version());equal(t.result(),v.result());}),
            new Case("immutable snapshots",()->{Task t=received();Task p=preflightPassed(t,0,START);equal(Status.RECEIVED,t.status());equal(0L,t.version());equal(t.plan(),p.plan());}),
            new Case("preflight cannot be bypassed",()->rejected(()->claimDispatch(received(),0,START,Duration.ofSeconds(1)))),
            new Case("stale version rejected",()->rejected(()->claimDispatch(ready(),0,START,Duration.ofSeconds(1)))),
            new Case("second dispatch claim rejected",()->rejected(()->claimDispatch(claimed(),2,START,Duration.ofSeconds(1)))),
            new Case("stale fence rejected",()->rejected(()->dispatched(claimed(),2,1,START))),
            new Case("zero lease rejected",()->rejected(()->claimDispatch(ready(),1,START,Duration.ZERO))),
            new Case("lease beyond deadline rejected",()->rejected(()->claimDispatch(ready(),1,START,Duration.ofSeconds(61)))),
            new Case("expired lease blocks dispatch confirmation",()->rejected(()->dispatched(claimed(),2,2,START.plusSeconds(10)))),
            new Case("active lease cannot be expired",()->rejected(()->uncertain(claimed(),2,2,START,Failure.LEASE_EXPIRED))),
            new Case("expired lease becomes unknown",()->equal(Status.UNKNOWN,uncertain(claimed(),2,2,START.plusSeconds(10),Failure.LEASE_EXPIRED).status())),
            new Case("deadline timeout becomes unknown",()->equal(Status.UNKNOWN,uncertain(sent(),3,2,START.plusSeconds(60),Failure.DEADLINE_EXPIRED).status())),
            new Case("early deadline timeout rejected",()->rejected(()->uncertain(sent(),3,2,START.plusSeconds(2),Failure.DEADLINE_EXPIRED))),
            new Case("late result requires reconciliation",()->{Task t=sent();rejected(()->receiveResult(t,3,START.plusSeconds(60),result(t)));}),
            new Case("unknown never authorizes fresh claim",()->rejected(()->claimDispatch(unknown(),4,START.plusSeconds(3),Duration.ofSeconds(1)))),
            new Case("verified late reconciliation accepted",()->{Task t=unknown();equal(Status.RESULT_RECEIVED,reconcileResult(t,4,START.plusSeconds(90),result(t)).status());}),
            new Case("unknown can fail after definitive no-dispatch proof",()->equal(Status.FAILED,confirmedNotDispatched(unknown(),4,START.plusSeconds(3)).status())),
            new Case("wrong request ID rejected",()->{Task t=sent();Result r=new Result(UUID.randomUUID(),t.plan().operation(),1,2,TARGET,COMMIT,BLOB,HASH);rejected(()->receiveResult(t,3,START.plusSeconds(2),r));}),
            new Case("wrong operation rejected",()->{Task t=sent();Result r=new Result(t.plan().requestId(),Operation.REVIEW_CONCEPTS,1,2,TARGET,COMMIT,BLOB,HASH);rejected(()->receiveResult(t,3,START.plusSeconds(2),r));}),
            new Case("wrong attempt rejected",()->{Task t=sent();Result r=new Result(t.plan().requestId(),t.plan().operation(),2,2,TARGET,COMMIT,BLOB,HASH);rejected(()->receiveResult(t,3,START.plusSeconds(2),r));}),
            new Case("wrong result target rejected",()->{Task t=sent();Result r=new Result(t.plan().requestId(),t.plan().operation(),1,2,new Target("example/synthetic","test/other","results/SYN.json"),COMMIT,BLOB,HASH);rejected(()->receiveResult(t,3,START.plusSeconds(2),r));}),
            new Case("wrong result fence rejected",()->{Task t=sent();Result r=new Result(t.plan().requestId(),t.plan().operation(),1,1,TARGET,COMMIT,BLOB,HASH);rejected(()->receiveResult(t,3,START.plusSeconds(2),r));}),
            new Case("duplicate result cannot mutate task",()->{Task t=arrived();rejected(()->receiveResult(t,4,START.plusSeconds(3),t.result()));}),
            new Case("validation cannot bypass receipt",()->rejected(()->contractValidated(sent(),3,START.plusSeconds(2),HASH))),
            new Case("wrong validated digest rejected",()->rejected(()->contractValidated(arrived(),4,START.plusSeconds(3),"d".repeat(64)))),
            new Case("contract rejection blocks task",()->equal(Status.BLOCKED,contractRejected(arrived(),4,START.plusSeconds(3)).status())),
            new Case("preflight denial blocks task",()->equal(Status.BLOCKED,preflightDenied(ready(),1,START).status())),
            new Case("conflicting result blocks task",()->equal(Status.BLOCKED,blockConflict(arrived(),4,START.plusSeconds(3)).status())),
            new Case("cancel allowed before dispatch",()->equal(Status.CANCELLED,cancelBeforeDispatch(ready(),1,START).status())),
            new Case("cancel cannot hide in-flight work",()->rejected(()->cancelBeforeDispatch(claimed(),2,START))),
            new Case("time cannot go backwards",()->rejected(()->contractValidated(arrived(),4,START,HASH))),
            new Case("result path traversal rejected",()->rejected(()->new Target("example/synthetic","test/synthetic","results/../other.json"))),
            new Case("expired task cannot be received",()->{Plan p=plan(Operation.REVIEW_CONCEPTS);rejected(()->receive(p,p.deadline()));}),
            new Case("blocked task cannot be validated",()->{Task t=contractRejected(arrived(),4,START.plusSeconds(3));rejected(()->contractValidated(t,5,START.plusSeconds(4),HASH));})
        };
        int passed=0;
        for(Case c:cases){c.action().run();passed++;System.out.println("PASS "+c.name());}
        // Demonstrates the caller-side CAS requirement, NOT a database or distributed lock test.
        Task initial=ready();AtomicReference<Task> slot=new AtomicReference<>(initial);AtomicInteger winners=new AtomicInteger();
        CountDownLatch gate=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(8)){
            var jobs=new java.util.ArrayList<java.util.concurrent.Future<?>>();
            for(int i=0;i<32;i++)jobs.add(pool.submit(()->{try{gate.await();Task next=claimDispatch(initial,1,START,Duration.ofSeconds(10));if(slot.compareAndSet(initial,next))winners.incrementAndGet();}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}}));
            gate.countDown();for(var job:jobs)job.get(5,TimeUnit.SECONDS);
        }
        equal(1,winners.get());equal(Status.DISPATCHING,slot.get().status());
        System.out.println("PASS 32 competing in-memory CAS claims; one winner");
        System.out.println("TOTAL "+(passed+1)+"/"+(cases.length+1));
    }
}
