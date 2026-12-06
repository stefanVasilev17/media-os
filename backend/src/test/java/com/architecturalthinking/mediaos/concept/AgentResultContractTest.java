package com.architecturalthinking.mediaos.concept;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import static org.junit.jupiter.api.Assertions.*;

class AgentResultContractTest {
    private static final ObjectMapper M=new ObjectMapper();
    private static final AgentResultContract.PolicyPins POLICY=new AgentResultContract.PolicyPins(
        "a".repeat(40),"b".repeat(40),"c".repeat(40));
    private static final String FIELD="payload.concepts[0].normalPath";
    private static final String LESSON="Explain a confirmed state before its consequence.";
    private static final Map<String,Integer> SCORES=Map.of("storytellingHook",16,"technicalAccuracy",16,
        "architecturalDepth",12,"visualStorytelling",12,"audienceRetention",8,"originality",8,
        "shortsPotential",4,"productionFeasibility",4);
    private record Chain(AgentResultContract.Input original,AgentResultContract.Input review,
                         AgentResultContract.Input revision,AgentResultContract.Input reevaluation) {
        AgentResultContract.Evidence validate() throws Exception {
            return AgentResultContract.validateChain(POLICY,original,review,revision,reevaluation);
        }
    }

    private static ObjectNode envelope(String id,String schema,String operation) {
        ObjectNode o=M.createObjectNode().put("requestId",id).put("knowledgeCommit",POLICY.knowledgeCommit())
            .put("contractCommit",POLICY.contractCommit());
        if(schema!=null)o.put("schemaVersion",schema).put("packCommit",POLICY.packCommit()).put("validationStatus","NOT_RUN");
        if(operation!=null)o.put("operation",operation).put("status","SUCCESS");
        return o;
    }
    private static AgentResultContract.Input input(String id,ObjectNode n) throws Exception {
        byte[] bytes=M.writeValueAsBytes(n);
        MessageDigest sha=MessageDigest.getInstance("SHA-1");
        sha.update(("blob "+bytes.length+"\0").getBytes(StandardCharsets.US_ASCII));
        var pin=new AgentArtifactPin("example/synthetic","d".repeat(40),"results/"+id+".json",HexFormat.of().formatHex(sha.digest(bytes)));
        return new AgentResultContract.Input(pin,id,bytes);
    }
    private static void ref(ObjectNode n,String key,AgentResultContract.Input in){
        n.set(key,M.valueToTree(in.pin()));
    }
    private static ObjectNode score(JsonNode p,int i) {
        JsonNode c=p.path("concepts").get(i);
        ObjectNode o=M.createObjectNode().put("index",i).put("title",c.path("title").asText())
            .put("seriesRole",c.path("seriesRole").asText()).put("total",80);
        ObjectNode d=o.putObject("dimensions"),r=o.putObject("rationale");
        SCORES.forEach((k,v)->{d.put(k,v);r.put(k,"Synthetic rubric explanation.");});
        return o;
    }
    private static ObjectNode finding(String id,String path) {
        return M.createObjectNode().put("id",id).put("severity","MAJOR").put("fieldPath",path)
            .put("evidence","Synthetic evidence.").put("correction","Clarify state.");
    }
    private static Chain build(int stage,Consumer<ObjectNode> mutate) throws Exception {
        ObjectNode v1=envelope("SYN-1",null,"GENERATE_CONCEPTS");
        ObjectNode payload=v1.putObject("payload").put("topic","Synthetic processing").put("sourceOrigin","CHATGPT");
        var concepts=payload.putArray("concepts");
        List<String> roles=List.of("ENTRY","BRIDGE","DEPTH");
        for(int i=0;i<3;i++){
            ObjectNode c=ConceptFixture.concept(M,""+i).put("seriesRole",roles.get(i));
            var beats=c.putArray("storyOutline");for(int j=0;j<12;j++)beats.add("Synthetic beat "+j);
            c.putArray("sources").addObject().put("reference","https://example.invalid/synthetic")
                .put("claim","Synthetic claim.").put("status","UNVERIFIED");
            concepts.add(c);
        }
        if(stage==1)mutate.accept(v1);
        var original=input("SYN-1",v1);
        ObjectNode qa=envelope("SYN-2","mediaos.concept-review.v1",null);
        ref(qa,"inputArtifact",original);qa.put("recommendation","REVISION_REQUIRED");
        qa.putArray("unresolvedClaims").add("Synthetic open question.");
        var qc=qa.putArray("concepts");
        for(int i=0;i<3;i++){
            ObjectNode c=score(payload,i);
            var fs=c.putArray("findings");if(i==0)fs.add(finding("F-1",FIELD));qc.add(c);
        }
        qa.putArray("batchFindings");
        if(stage==2)mutate.accept(qa);
        var review=input("SYN-2",qa);
        ObjectNode v2=envelope("SYN-3","mediaos.concept-revision.v1","REVISE_CONCEPTS");
        ref(v2,"sourceArtifact",original);ref(v2,"reviewArtifact",review);
        v2.put("sourceRevision",1).put("targetRevision",2);
        ObjectNode p2=payload.deepCopy();v2.set("payload",p2);
        ((ObjectNode)p2.path("concepts").get(0)).put("normalPath","Confirmed durable state permits the next action.");
        v2.set("unresolvedClaims",qa.get("unresolvedClaims").deepCopy());
        ObjectNode j=v2.putArray("correctionJournal").addObject().put("findingId","F-1")
            .put("originalFieldPath",FIELD).put("disposition","CHANGED").put("reason","Explain state.")
            .put("verificationStatus","PENDING_QA").put("globalLearningStatus","NOT_APPROVED")
            .put("scope","CONCEPT").put("proposedLearning",LESSON);
        j.putArray("changedPaths").add(FIELD);
        if(stage==3)mutate.accept(v2);
        var revision=input("SYN-3",v2);
        ObjectNode r=envelope("SYN-4","mediaos.concept-reevaluation.v1","REEVALUATE_CONCEPTS");
        ref(r,"sourceArtifact",original);ref(r,"reviewArtifact",review);ref(r,"revisionArtifact",revision);
        r.put("scoringProtocol","Synthetic separate review.").put("recommendation","REVISION_REQUIRED");
        var rc=r.putArray("concepts");
        for(int i=0;i<3;i++)rc.add(score(p2,i).put("baselineTotal",80).put("delta",0));
        r.putArray("findingReviews").addObject().put("findingId","F-1").put("fieldPath",FIELD)
            .put("status","RESOLVED").put("evidence","Synthetic evidence.").put("nextAction","Review.");
        r.putArray("regressions");
        r.putArray("learningReviews").addObject().put("findingId","F-1").put("proposedLearning",LESSON)
            .put("recommendation","REFINE").put("reason","Synthetic rationale.").put("regressionCheck","Test state.")
            .put("globalLearningStatus","NOT_APPROVED");
        var sources=r.putArray("sourceChecks");
        for(int i=0;i<3;i++)sources.addObject().put("fieldPath","payload.concepts["+i+"].sources[0]")
            .put("reference","https://example.invalid/synthetic").put("claim","Synthetic claim.")
            .put("status","UNVERIFIED").put("evidence","No external source read.");
        r.set("unresolvedClaims",v2.get("unresolvedClaims").deepCopy());
        r.putObject("comparison").put("baselineTotal",240).put("revisedTotal",240).put("delta",0)
            .put("baselineAverage",80).put("revisedAverage",80).put("summary","Synthetic comparison.");
        if(stage==4)mutate.accept(r);
        return new Chain(original,review,revision,input("SYN-4",r));
    }
    private static void rejects(int stage,Consumer<ObjectNode> mutate) throws Exception {
        Chain chain=build(stage,mutate);
        assertThrows(IllegalArgumentException.class,chain::validate);
    }
    @Test void acceptsSyntheticChain() throws Exception {
        var e=build(0,n->{}).validate();
        assertEquals(1,e.changedPaths());assertEquals(1,e.findings());assertEquals(1,e.lessons());
        assertEquals(4,e.sha256().size());
    }
    @Test void validatesCompletedPrefixes() throws Exception {
        var c=build(0,n->{});
        assertEquals(1,AgentResultContract.validatePrefix(POLICY,List.of(c.original())).sha256().size());
        assertEquals(1,AgentResultContract.validatePrefix(POLICY,List.of(c.original(),c.review())).findings());
        assertEquals(1,AgentResultContract.validatePrefix(POLICY,List.of(c.original(),c.review(),c.revision())).changedPaths());
        assertThrows(IllegalArgumentException.class,()->AgentResultContract.validatePrefix(POLICY,List.of()));
        assertThrows(IllegalArgumentException.class,()->AgentResultContract.validatePrefix(POLICY,List.of(c.original(),c.original())));
    }
    @Test void rejectsWrongOriginalContract() throws Exception {
        var c=build(1,n->((ObjectNode)n.path("payload").path("concepts").get(0)).put("targetDurationSeconds",719));
        assertThrows(org.springframework.web.server.ResponseStatusException.class,c::validate);
    }
    @Test void rejectsScoreSum() throws Exception {
        rejects(2,n->((ObjectNode)n.path("concepts").get(0)).put("total",81));
    }
    @Test void rejectsOutOfRangeDimension() throws Exception {
        rejects(2,n->((ObjectNode)n.path("concepts").get(0).path("dimensions")).put("shortsPotential",6));
    }
    @Test void rejectsMissingFindingPath() throws Exception {
        rejects(2,n->((ObjectNode)n.path("concepts").get(0).path("findings").get(0)).put("fieldPath","payload.concepts[99].normalPath"));
    }
    @Test void rejectsWrongLineage() throws Exception {
        rejects(3,n->((ObjectNode)n.path("sourceArtifact")).put("commit","e".repeat(40)));
    }
    @Test void rejectsUnloggedChange() throws Exception {
        rejects(3,n->((ObjectNode)n.path("payload").path("concepts").get(1)).put("hook","Unlogged change."));
    }
    @Test void rejectsFakeChange() throws Exception {
        rejects(3,n->((ObjectNode)n.path("correctionJournal").get(0)).putArray("changedPaths").add("payload.concepts[0].hook"));
    }
    @Test void rejectsMissingJournal() throws Exception {
        rejects(3,n->n.putArray("correctionJournal"));
    }
    @Test void rejectsProtectedSourceChange() throws Exception {
        rejects(3,n->((ObjectNode)n.path("payload").path("concepts").get(0).path("sources").get(0)).put("claim","Altered claim."));
    }
    @Test void rejectsAutomaticLearningApproval() throws Exception {
        rejects(3,n->((ObjectNode)n.path("correctionJournal").get(0)).put("globalLearningStatus","APPROVED"));
        rejects(4,n->((ObjectNode)n.path("learningReviews").get(0)).put("globalLearningStatus","APPROVED"));
    }
    @Test void rejectsFalseJavaPass() throws Exception {
        rejects(4,n->n.put("validationStatus","PASS"));
    }
    @Test void rejectsWrongDeltaOrAverage() throws Exception {
        rejects(4,n->((ObjectNode)n.path("concepts").get(0)).put("delta",1));
        rejects(4,n->((ObjectNode)n.path("comparison")).put("revisedAverage",80.01));
    }
    @Test void rejectsMissingLearningOrFinding() throws Exception {
        rejects(4,n->n.putArray("learningReviews"));
        rejects(4,n->n.putArray("findingReviews"));
    }
    @Test void rejectsSourceClaimMismatch() throws Exception {
        rejects(4,n->((ObjectNode)n.path("sourceChecks").get(0)).put("claim","Different claim."));
    }
    @Test void rejectsNonexistentRegressionPath() throws Exception {
        rejects(4,n->n.putArray("regressions").add(finding("REG-1","payload.concepts[0].doesNotExist")));
    }
    @Test void rejectsTamperedBytes() throws Exception {
        var chain=build(0,n->{});
        var original=chain.original();
        byte[] altered=original.bytes().clone();altered[0]='[';
        var bad=new AgentResultContract.Input(original.pin(),original.requestId(),altered);
        assertThrows(IllegalArgumentException.class,()->AgentResultContract.validateChain(
            POLICY,bad,chain.review(),chain.revision(),chain.reevaluation()));
    }
}
