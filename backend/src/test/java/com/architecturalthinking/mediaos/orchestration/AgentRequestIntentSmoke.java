package com.architecturalthinking.mediaos.orchestration;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;

/** Synthetic, JDK-only, no I/O beyond the test report. */
public final class AgentRequestIntentSmoke {
    private static final UUID ID=UUID.fromString("d85a51d1-ae8a-4cf5-bf09-d63ba10e7024");
    private static final String HASH="a".repeat(64),COMMIT="b".repeat(40),BLOB="c".repeat(40);
    private static final Target TARGET=new Target("example/private","test/synthetic","results/SYN.json");
    private static final AgentRequestIntent.PrivateInput INPUT=new AgentRequestIntent.PrivateInput("example/private",COMMIT,"requests/SYN.json",BLOB,HASH);
    private static Plan plan(UUID id,Operation op,int attempt,String hash,Target target){return new Plan(id,ID,op,attempt,hash,COMMIT,COMMIT,COMMIT,target,Instant.parse("2026-01-01T00:01:00Z"));}
    private static AgentRequestIntent intent(Operation op){return new AgentRequestIntent(ID,op,INPUT,"example/public",COMMIT);}
    private static void check(boolean value){if(!value)throw new AssertionError("Unexpected result");}
    private static void rejects(Runnable r){try{r.run();}catch(IllegalArgumentException expected){return;}throw new AssertionError("Expected rejection");}
    private record Case(String label,Runnable run){}
    public static void main(String[] args){
        var i=intent(Operation.GENERATE_CONCEPTS);
        Case[] tests={
            new Case("all four operations bind to trusted plan",()->{for(Operation op:Operation.values())intent(op).verifyPlan(plan(ID,op,1,HASH,TARGET));}),
            new Case("exact two-field opaque marker",()->check(new String(i.publicMarker(),StandardCharsets.UTF_8).equals("{\"requestId\":\""+ID+"\",\"operation\":\"GENERATE_CONCEPTS\"}\n"))),
            new Case("deterministic public branch path title",()->check(i.publicBranch().equals("agent-requests/"+ID)&&i.publicPath().equals("docs/engineering/agent-requests/"+ID+".json")&&i.publicTitle().equals("MEDIAOS-AGENT "+ID))),
            new Case("marker bytes are independent copies",()->{byte[] bytes=i.publicMarker();bytes[0]=0;check(i.publicMarker()[0]=='{');}),
            new Case("no private paths, hashes or pins in public marker",()->{String m=new String(i.publicMarker(),StandardCharsets.UTF_8);check(!m.contains(INPUT.repository())&&!m.contains(INPUT.path())&&!m.contains(HASH)&&!m.contains(COMMIT)&&!m.contains(BLOB));}),
            new Case("wrong request ID rejected",()->rejects(()->i.verifyPlan(plan(UUID.randomUUID(),i.operation(),1,HASH,TARGET)))),
            new Case("wrong operation rejected",()->rejects(()->i.verifyPlan(plan(ID,Operation.REVIEW_CONCEPTS,1,HASH,TARGET)))),
            new Case("second attempt rejected",()->rejects(()->i.verifyPlan(plan(ID,i.operation(),2,HASH,TARGET)))),
            new Case("wrong input digest rejected",()->rejects(()->i.verifyPlan(plan(ID,i.operation(),1,"d".repeat(64),TARGET)))),
            new Case("wrong private target repository rejected",()->rejects(()->i.verifyPlan(plan(ID,i.operation(),1,HASH,new Target("example/other","test/synthetic","results/SYN.json"))))),
            new Case("private input and output collision rejected",()->{var same=new AgentRequestIntent(ID,i.operation(),new AgentRequestIntent.PrivateInput(INPUT.repository(),COMMIT,TARGET.path(),BLOB,HASH),"example/public",COMMIT);rejects(()->same.verifyPlan(plan(ID,i.operation(),1,HASH,TARGET)));}),
            new Case("public and private repo equality rejected",()->rejects(()->new AgentRequestIntent(ID,i.operation(),INPUT,"Example/PRIVATE",COMMIT))),
            new Case("private path traversal rejected",()->rejects(()->new AgentRequestIntent.PrivateInput(INPUT.repository(),COMMIT,"requests/../secret.json",BLOB,HASH))),
            new Case("invalid immutable base rejected",()->rejects(()->new AgentRequestIntent(ID,i.operation(),INPUT,"example/public","main"))),
            new Case("invalid private blob rejected",()->rejects(()->new AgentRequestIntent.PrivateInput(INPUT.repository(),COMMIT,INPUT.path(),"not-a-blob",HASH)))
        };
        int passed=0;for(Case t:tests){t.run().run();passed++;System.out.println("PASS "+t.label());}
        System.out.println("TOTAL "+passed+"/"+tests.length);
    }
}
