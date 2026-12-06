package com.architecturalthinking.mediaos.orchestration;

import javax.sql.DataSource;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.sql.SQLException;
import java.time.*;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;

/** JDK-only boundary tests; does not emulate PostgreSQL transaction semantics. */
public final class AgentDispatchEvidenceStoreSmoke {
    private static final Instant START=Instant.parse("2026-01-01T00:00:00Z");
    private static final String SHA="a".repeat(64),COMMIT="b".repeat(40),BLOB="c".repeat(40);
    private static final UUID ID=UUID.randomUUID();
    private static final Plan PLAN=new Plan(ID,ID,Operation.GENERATE_CONCEPTS,1,SHA,COMMIT,COMMIT,COMMIT,
        new Target("example/private","test/synthetic","results/SYN.json"),START.plusSeconds(60));
    private static final AgentRequestIntent INTENT=new AgentRequestIntent(ID,PLAN.operation(),new AgentRequestIntent.PrivateInput(
        "example/private",COMMIT,"requests/SYN.json",BLOB,SHA),"example/public",COMMIT);
    private static final Task READY=preflightPassed(receive(PLAN,START),0,START);
    private static final Task CLAIM=claimDispatch(READY,1,START,Duration.ofSeconds(10));
    private static final AtomicInteger CONNECTIONS=new AtomicInteger(),AUTH=new AtomicInteger();
    private static final DataSource DB=(DataSource)Proxy.newProxyInstance(DataSource.class.getClassLoader(),new Class<?>[]{DataSource.class},(p,m,a)->{
        if(m.getName().equals("getConnection")){CONNECTIONS.incrementAndGet();throw new SQLException("Synthetic unavailable DB");}
        throw new UnsupportedOperationException();
    });
    private static AgentDispatchEvidenceStore.Grant grant(Task t,AgentRequestIntent i){return new AgentDispatchEvidenceStore.Grant(UUID.randomUUID(),"test-actor",t,i,START.plusSeconds(10));}
    private static AgentDispatchEvidenceStore store(boolean enabled,AgentDispatchEvidenceStore.Authority a){return new AgentDispatchEvidenceStore(DB,a,enabled);}
    private static void check(boolean yes){if(!yes)throw new AssertionError("Unexpected result");}
    private static int passed;
    private static void pass(String s){passed++;System.out.println("PASS "+s);}
    public static void main(String[] args)throws Exception{
        var disabled=store(false,(t,i)->{AUTH.incrementAndGet();return grant(t,i);});
        check(!disabled.consume(CLAIM,INTENT)&&AUTH.get()==0&&CONNECTIONS.get()==0);pass("disabled store never calls authority or DB");
        var denied=store(true,(t,i)->{AUTH.incrementAndGet();return null;});
        check(!denied.consume(CLAIM,INTENT)&&AUTH.get()==1&&CONNECTIONS.get()==0);pass("denied authority blocks DB");
        check(!denied.consume(READY,INTENT)&&AUTH.get()==1);pass("preflight alone not eligible");
        check(!denied.consume(null,INTENT)&&!denied.consume(CLAIM,null)&&AUTH.get()==1);pass("missing input rejected");
        var wrong=new AgentRequestIntent(ID,Operation.REVIEW_CONCEPTS,INTENT.input(),INTENT.publicRepository(),COMMIT);
        check(!denied.consume(CLAIM,wrong)&&AUTH.get()==1);pass("operation mismatch rejected");
        var malformed=new Task(PLAN,Status.DISPATCHING,3,2,START,START.plusSeconds(10),null,null);
        check(!denied.consume(malformed,INTENT)&&AUTH.get()==1);pass("stale claim version rejected");
        var late=new Task(PLAN,Status.DISPATCHING,2,2,START,START.plusSeconds(61),null,null);
        check(!denied.consume(late,INTENT)&&AUTH.get()==1);pass("lease beyond deadline rejected");
        check(!store(true,(t,i)->grant(READY,i)).consume(CLAIM,INTENT)&&CONNECTIONS.get()==0);pass("grant bound to exact claim");
        var different=new AgentRequestIntent(ID,PLAN.operation(),INTENT.input(),"example/other",COMMIT);
        check(!store(true,(t,i)->grant(t,different)).consume(CLAIM,INTENT)&&CONNECTIONS.get()==0);pass("grant bound to exact intent");
        try{store(true,(t,i)->{throw new IOException("verification unavailable");}).consume(CLAIM,INTENT);throw new AssertionError();}catch(IOException expected){check(CONNECTIONS.get()==0);}pass("authority error fails before DB");
        try{store(true,AgentDispatchEvidenceStoreSmoke::grant).consume(CLAIM,INTENT);throw new AssertionError();}catch(IOException expected){check(CONNECTIONS.get()==1);}pass("DB failure cannot authorize dispatch");
        Task unknown=uncertain(CLAIM,2,2,START.plusSeconds(11),Failure.LEASE_EXPIRED);
        check(AgentDispatchEvidenceStore.bindEligible(unknown,INTENT)&&!AgentDispatchEvidenceStore.eligible(unknown,INTENT));pass("restarted UNKNOWN task eligible for evidence only");
        check(!AgentDispatchEvidenceStore.bindEligible(READY,INTENT));pass("preflight cannot bind receipt");
        check(disabled.bind(CLAIM,INTENT,null)==AgentDispatchEvidenceStore.Binding.NOT_VERIFIED);pass("disabled receipt bind does not inspect remote");
        var delivery=new AgentTriggerDelivery("example/public","example/private",Clock.fixed(START,ZoneOffset.UTC),new AgentTriggerDelivery.Port(){
            public AgentTriggerDelivery.Observation inspect(AgentTriggerDelivery.PublicRequest r){return new AgentTriggerDelivery.Observation(true,COMMIT,null,java.util.List.of());}
            public void createDraft(AgentTriggerDelivery.PublicRequest r){throw new AssertionError("Unexpected remote write");}
        },(t,i)->{throw new AssertionError("Unexpected consume");});
        check(denied.bind(unknown,INTENT,delivery)==AgentDispatchEvidenceStore.Binding.NOT_VERIFIED&&CONNECTIONS.get()==1);pass("missing remote evidence never writes receipt");
        System.out.println("TOTAL "+passed+"/15");
    }
}
