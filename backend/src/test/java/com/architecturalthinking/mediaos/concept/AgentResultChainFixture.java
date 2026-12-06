package com.architecturalthinking.mediaos.concept;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Synthetic-only fixture shared by contract and PostgreSQL ingestion tests. */
public final class AgentResultChainFixture {
    private AgentResultChainFixture() {}
    private static final ObjectMapper M = new ObjectMapper();
    private static final String FIELD="payload.concepts[0].normalPath";
    private static final String LESSON="Explain a confirmed state before its consequence.";
    private static final Map<String,Integer> SCORES=Map.of("storytellingHook",16,"technicalAccuracy",16,
        "architecturalDepth",12,"visualStorytelling",12,"audienceRetention",8,"originality",8,
        "shortsPotential",4,"productionFeasibility",4);
    public record Chain(AgentResultContract.PolicyPins policy, AgentResultContract.Input original,AgentResultContract.Input review,
                         AgentResultContract.Input revision,AgentResultContract.Input reevaluation) {
        public AgentResultContract.Evidence validate() throws Exception {
            return AgentResultContract.validateChain(policy,original,review,revision,reevaluation);
        }
    }

    private static ObjectNode envelope(AgentResultContract.PolicyPins policy, String id,String schema,String operation) {
        ObjectNode o=M.createObjectNode().put("requestId",id).put("knowledgeCommit",policy.knowledgeCommit())
            .put("contractCommit",policy.contractCommit());
        if(schema!=null)o.put("schemaVersion",schema).put("packCommit",policy.packCommit()).put("validationStatus","NOT_RUN");
        if(operation!=null)o.put("operation",operation).put("status","SUCCESS");
        return o;
    }
    private static AgentResultContract.Input input(String repository,String commit,String id,ObjectNode n) throws Exception {
        byte[] bytes=M.writeValueAsBytes(n);
        MessageDigest sha=MessageDigest.getInstance("SHA-1");
        sha.update(("blob "+bytes.length+"\0").getBytes(StandardCharsets.US_ASCII));
        var pin=new AgentArtifactPin(repository,commit,"results/"+id+".json",HexFormat.of().formatHex(sha.digest(bytes)));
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
    public static Chain build(AgentResultContract.PolicyPins policy, List<String> ids, String repository,
                              List<String> commits, int stage, Consumer<ObjectNode> mutate) throws Exception {
        if (ids.size() != 4 || commits.size() != 4) throw new IllegalArgumentException("Four synthetic artifact identities required");
        ObjectNode v1=envelope(policy,ids.get(0),null,"GENERATE_CONCEPTS");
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
        var original=input(repository,commits.get(0),ids.get(0),v1);
        ObjectNode qa=envelope(policy,ids.get(1),"mediaos.concept-review.v1",null);
        ref(qa,"inputArtifact",original);qa.put("recommendation","REVISION_REQUIRED");
        qa.putArray("unresolvedClaims").add("Synthetic open question.");
        var qc=qa.putArray("concepts");
        for(int i=0;i<3;i++){
            ObjectNode c=score(payload,i);
            var fs=c.putArray("findings");if(i==0)fs.add(finding("F-1",FIELD));qc.add(c);
        }
        qa.putArray("batchFindings");
        if(stage==2)mutate.accept(qa);
        var review=input(repository,commits.get(1),ids.get(1),qa);
        ObjectNode v2=envelope(policy,ids.get(2),"mediaos.concept-revision.v1","REVISE_CONCEPTS");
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
        var revision=input(repository,commits.get(2),ids.get(2),v2);
        ObjectNode r=envelope(policy,ids.get(3),"mediaos.concept-reevaluation.v1","REEVALUATE_CONCEPTS");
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
        return new Chain(policy,original,review,revision,input(repository,commits.get(3),ids.get(3),r));
    }
}
