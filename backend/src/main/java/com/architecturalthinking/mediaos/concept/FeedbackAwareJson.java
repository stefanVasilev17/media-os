package com.architecturalthinking.mediaos.concept;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.architecturalthinking.mediaos.concept.FeedbackAwareContract.*;

/** Rebuild expected input from the server-owned V132 packet; parse untrusted offline result text strictly. */
final class FeedbackAwareJson {
    static final String INPUT="mediaos.feedback-aware-agent-input.v2";
    static final String REVISION="mediaos.feedback-aware-agent-revision.v2";
    static final String QA="mediaos.feedback-aware-agent-qa.v2";
    private final ObjectMapper json=new ObjectMapper().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS,DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
            DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES,DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
        .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS);
    record Handoff(String schemaVersion,Binding binding,JsonNode input,List<Directive> directives) {}
    record RevisionEnvelope(String schemaVersion,Binding binding,List<JsonNode> concepts,List<String> changedPaths,List<Journal> journal) {}
    record QaEnvelope(String schemaVersion,Binding binding,String revisionSha256,List<Review> reviews,List<UUID> unresolvedFeedbackIds,
                      List<Regression> regressions,List<Learning> learningReviews,String recommendation,String globalLearningStatus) {}
    record RevisionCheck(String revisionSha256,boolean advisoryOnly,boolean deliveryVerified) {}
    record Validation(String revisionSha256,String qaSha256,Verdict verdict,List<Review> reviews,List<Regression> regressions,List<Learning> learningReviews) {}

    Handoff input(FeedbackRevisionService.Packet packet,UUID target,UUID revisionRequest,UUID qaRequest){
        require(packet!=null&&target!=null&&revisionRequest!=null&&qaRequest!=null&&!target.equals(packet.sourceAgentRun()));
        JsonNode p=packet.input();
        require(p!=null&&"mediaos.director-feedback-input.v1".equals(p.path("schemaVersion").asText())
            &&packet.sha256().equals(ConceptContract.hash(json,p))
            &&packet.packetId().toString().equals(p.path("packetId").asText())
            &&packet.sourceBatch().toString().equals(p.path("sourceBatch").asText())
            &&packet.sourceRevision()==p.path("sourceRevision").asInt());
        List<JsonNode> concepts=array(p.path("concepts"));
        ConceptContract.validateBatch(p.path("topic").asText(),p.path("sourceOrigin").asText(),concepts);
        List<JsonNode> pins=array(p.path("sourcePins"));require(pins.size()==3);
        Set<UUID> sourceIds=new HashSet<>();
        for(int i=0;i<3;i++){
            var pin=pins.get(i);require(String.valueOf((char)('A'+i)).equals(pin.path("conceptKey").asText())
                &&sourceIds.add(UUID.fromString(pin.path("conceptRevisionId").asText()))
                &&ConceptContract.hash(json,concepts.get(i)).equals(pin.path("sha256").asText()));
        }
        List<Directive> directives=new ArrayList<>();Set<UUID> selected=new HashSet<>();
        for(JsonNode f:array(p.path("feedback"))){
            UUID id=UUID.fromString(f.path("id").asText());
            String key=f.path("conceptKey").asText(),field=f.path("field").asText();
            require(selected.add(id)&&key.matches("[ABC]")&&DirectorFeedbackContract.FIELDS.contains(field));
            var pin=pins.get(key.charAt(0)-'A');
            require(f.path("revision").asInt()==packet.sourceRevision()
                &&pin.path("conceptRevisionId").equals(f.path("conceptRevisionId"))&&pin.path("sha256").equals(f.path("sha256"))
                &&concepts.get(key.charAt(0)-'A').has(field));
            directives.add(directive(id,key,field));
        }
        require(!directives.isEmpty()&&directives.size()<=10);
        ObjectNode body=json.createObjectNode().put("schemaVersion",INPUT).put("targetRun",target.toString())
            .put("revisionRequest",revisionRequest.toString()).put("qaRequest",qaRequest.toString());
        body.set("packet",p.deepCopy());body.set("directives",json.valueToTree(directives));
        var b=new Binding(packet.packetId(),packet.sha256(),packet.sourceBatch(),packet.sourceRevision(),target,revisionRequest,qaRequest,ConceptContract.hash(json,body));
        validateBinding(b);
        return new Handoff(INPUT,b,body,List.copyOf(directives));
    }

    /** Parse/validate revision shape and calculate canonical digest for independent offline QA. */
    RevisionCheck revisionCheck(Handoff input,String raw) throws IOException {
        var parsed=parseRevision(input,raw);
        return new RevisionCheck(parsed.sha256(),true,false);
    }
    private record Parsed(Revision revision,Map<String,String> before,Map<String,String> after,String sha256) {}
    private Parsed parseRevision(Handoff input,String raw) throws IOException {
        JsonNode n=parse(raw);
        RevisionEnvelope r=json.treeToValue(n,RevisionEnvelope.class);
        require(REVISION.equals(r.schemaVersion())&&input.binding().equals(r.binding()));
        JsonNode p=input.input().path("packet");
        ConceptContract.validateBatch(p.path("topic").asText(),p.path("sourceOrigin").asText(),r.concepts());
        var before=fieldHashes(array(p.path("concepts")));var after=fieldHashes(r.concepts());
        // Before QA, use the same complete revision validator with a synthetic conservative review.
        // This is a shape check only; it is never returned as actual QA evidence.
        require(r.journal()!=null);
        var reviews=input.directives().stream().map(d->new Review(d.feedbackId(),d.path(),d.editable()?"UNRESOLVED":"DEFERRED","Offline revision check only","Independent QA required")).toList();
        List<Learning> lessons=new ArrayList<>();
        for(var j:r.journal())if(j!=null&&j.learningCandidate()!=null)lessons.add(new Learning(j.feedbackId(),j.learningCandidate(),"REFINE","Independent QA required","Independent QA required"));
        String hash=ConceptContract.hash(json,n);
        var revision=new Revision(r.binding(),r.changedPaths(),r.journal());
        FeedbackAwareContract.validate(input.binding(),input.directives(),before,after,revision,hash,
            new Qa(input.binding(),hash,reviews,reviews.stream().map(Review::feedbackId).toList(),List.of(),lessons,"REVISION_REQUIRED","NOT_APPROVED"));
        return new Parsed(revision,before,after,hash);
    }
    Validation validate(Handoff input,String rawRevision,String rawQa) throws IOException {
        var r=parseRevision(input,rawRevision);JsonNode n=parse(rawQa);
        QaEnvelope q=json.treeToValue(n,QaEnvelope.class);require(QA.equals(q.schemaVersion()));
        var qa=new Qa(q.binding(),q.revisionSha256(),q.reviews(),q.unresolvedFeedbackIds(),q.regressions(),q.learningReviews(),q.recommendation(),q.globalLearningStatus());
        var verdict=FeedbackAwareContract.validate(input.binding(),input.directives(),r.before(),r.after(),r.revision(),r.sha256(),qa);
        return new Validation(r.sha256(),ConceptContract.hash(json,n),verdict,List.copyOf(q.reviews()),List.copyOf(q.regressions()),List.copyOf(q.learningReviews()));
    }
    record AcceptedDraft(Validation validation,List<JsonNode> concepts,JsonNode revisionMetadata,JsonNode qaDocument) {}
    AcceptedDraft acceptedDraft(Handoff input,String rawRevision,String rawQa)throws IOException{
        Validation validation=validate(input,rawRevision,rawQa);
        ObjectNode revision=(ObjectNode)parse(rawRevision);
        List<JsonNode> concepts=array(revision.remove("concepts"));
        return new AcceptedDraft(validation,List.copyOf(concepts),revision,parse(rawQa));
    }
    private JsonNode parse(String raw)throws IOException{
        require(raw!=null&&raw.length()<=200000&&raw.getBytes(StandardCharsets.UTF_8).length<=200000);
        JsonNode n=json.readTree(raw);inspect(n,0);require(n.isObject());return n;
    }
    private static void inspect(JsonNode n,int depth){
        require(n!=null&&depth<=16);
        if(n.isTextual())ConceptContract.bounded(n.textValue(),0,4000,"offline contract text");
        if(n.isContainerNode()){require(n.size()<=256);n.forEach(v->inspect(v,depth+1));}
    }
    private Map<String,String> fieldHashes(List<JsonNode> concepts){
        require(concepts!=null&&concepts.size()==3);Map<String,String> result=new HashMap<>();
        for(int i=0;i<3;i++){
            String prefix="payload.concepts["+i+"].";
            concepts.get(i).fields().forEachRemaining(e->result.put(prefix+e.getKey(),ConceptContract.hash(json,e.getValue())));
        }
        return result;
    }
    private static List<JsonNode> array(JsonNode n){require(n.isArray());List<JsonNode> list=new ArrayList<>();n.forEach(list::add);return list;}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Offline feedback contract mismatch");}
}
