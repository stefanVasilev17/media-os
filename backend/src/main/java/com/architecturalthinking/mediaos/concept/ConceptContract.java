package com.architecturalthinking.mediaos.concept;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

public final class ConceptContract {
    public static final String POLICY = "AT-ADP-v1.0/2026-12-05";
    private static final Set<String> FIELDS = Set.of("schemaVersion","channelKey","title","hook",
        "centralQuestion","viewerPromise","architecturalConflict","humanBusinessConsequence",
        "storyOutline","normalPath","failurePath","ahaMoments","shorts","seriesRole",
        "relatedEpisodeReferences","architectureNodes","sources","assumptions","openQuestions",
        "scores","componentCandidates","effort","risks","thumbnailConcept","targetDurationSeconds",
        "policyReference");
    private ConceptContract() {}
    public record BatchInput(String topic, String sourceOrigin, List<JsonNode> concepts) {}
    public record RevisionInput(int expectedRevision, List<JsonNode> concepts) {}
    public record ApprovalInput(int expectedRevision, UUID conceptRevisionId, String expectedHash,
        UUID requestId, String decision, String directorNote, String mode, String episodeNumber,
        UUID targetEpisodeId, Integer expectedBriefRevision) {}

    static void validateBatch(String topic, String origin, List<JsonNode> concepts) {
        bounded(topic, 3, 260, "topic");
        if (!Set.of("CHATGPT","MANUAL").contains(Objects.toString(origin,""))) bad("Invalid source origin.");
        validateConcepts(concepts);
    }
    static void validateConcepts(List<JsonNode> concepts) {
        if (concepts == null || concepts.size()!=3) bad("Exactly three concepts required.");
        Set<String> titles=new HashSet<>(), conflicts=new HashSet<>();
        for (JsonNode c:concepts) {
            if(c==null || !c.isObject()) bad("Concept must be a JSON object.");
            inspect(c,0);
            if(c.toString().getBytes(StandardCharsets.UTF_8).length>40000) bad("Concept exceeds text metadata limit.");
            keys(c,FIELDS);
            if(!"mediaos.concept.v1".equals(c.path("schemaVersion").asText())
                || !"architectural-thinking".equals(c.path("channelKey").asText())
                || !POLICY.equals(c.path("policyReference").asText())) bad("Incorrect concept schema, channel or policy.");
            for(String field:List.of("title","hook","centralQuestion","viewerPromise","architecturalConflict",
                "humanBusinessConsequence","normalPath","failurePath","effort","thumbnailConcept"))
                required(c,field,field.equals("title")?260:1800);
            if(!titles.add(normal(c.path("title").asText())) || !conflicts.add(normal(c.path("architecturalConflict").asText())))
                bad("Concept titles and conflicts must differ.");
            for(String field:List.of("storyOutline","ahaMoments","architectureNodes","assumptions","openQuestions","risks","relatedEpisodeReferences"))
                strings(c,field,field.equals("storyOutline")||field.equals("ahaMoments")?3:field.equals("architectureNodes")?1:0);
            if(!Set.of("ENTRY","BRIDGE","DEPTH").contains(c.path("seriesRole").asText())) bad("Invalid series role.");
            JsonNode runtime=c.path("targetDurationSeconds");
            if(!runtime.isIntegralNumber() || !runtime.canConvertToInt() || runtime.intValue()!=720) bad("V1 requires 720-second planning target; deviations require separate review.");
            JsonNode shorts=array(c,"shorts",3);
            Set<String> kinds=new HashSet<>(), hooks=new HashSet<>();
            for(JsonNode s:shorts) {
                keys(s,Set.of("type","hook","mechanism","payoff","verticalIntent"));
                required(s,"hook",1200); required(s,"mechanism",1200); required(s,"payoff",1200);
                required(s,"verticalIntent",1200);
                String kind=required(s,"type",30);
                if(!Set.of("PARADOX","MECHANISM","TRADE_OFF").contains(kind)||!hooks.add(normal(s.path("hook").asText()))) bad("Shorts must have distinct hooks and supported types.");
                kinds.add(kind);
            }
            if(kinds.size()!=3||shorts.size()!=3) bad("Require paradox, mechanism and trade-off Shorts.");
            for(JsonNode s:array(c,"sources",0)) {
                keys(s,Set.of("reference","claim","status"));
                required(s,"reference",1800); required(s,"claim",1200);
                if(!Set.of("VERIFIED","PROVISIONAL","UNVERIFIED").contains(s.path("status").asText())) bad("Explicit source status required.");
            }
            if(c.path("sources").isEmpty() && c.path("openQuestions").isEmpty()) bad("Without sources, unresolved questions must be explicit.");
            JsonNode scores=c.path("scores");
            keys(scores,Set.of("viewPotential","premiumAudienceFit","visualStorytelling","engineeringDepth","rationale","confidence"));
            for(String metric:List.of("viewPotential","premiumAudienceFit","visualStorytelling","engineeringDepth")){
                JsonNode score=scores.path(metric);
                if(!(score.isNull() || score.isIntegralNumber() && score.canConvertToInt() && score.intValue()>=0 && score.intValue()<=100))
                    bad("Score must be null or integer 0–100: "+metric);
            }
            required(scores,"rationale",1800);
            if(!Set.of("LOW","MEDIUM","HIGH","UNKNOWN").contains(scores.path("confidence").asText())) bad("Score confidence required.");
            for(JsonNode candidate:array(c,"componentCandidates",0)) {
                keys(candidate,Set.of("name","status","evidence","version"));
                required(candidate,"name",160);
                String state=required(candidate,"status",20);
                if(!Set.of("UNKNOWN","REUSE","EXTEND","NEW").contains(state)) bad("Invalid component status.");
                if(!"UNKNOWN".equals(state)) required(candidate,"evidence",1200);
                if(candidate.has("version")) required(candidate,"version",100);
            }
        }
    }
    static String brief(JsonNode c, String hash) {
        String value="Approved concept SHA-256: "+hash+"\nTitle: "+c.path("title").asText()
            +"\nHook: "+c.path("hook").asText()+"\nQuestion: "+c.path("centralQuestion").asText()
            +"\nViewer promise: "+c.path("viewerPromise").asText()+"\nConflict: "+c.path("architecturalConflict").asText()
            +"\nConsequence: "+c.path("humanBusinessConsequence").asText()+"\nOutline: "+c.path("storyOutline")
            +"\nNormal path: "+c.path("normalPath").asText()+"\nFailure path: "+c.path("failurePath").asText()
            +"\nAha: "+c.path("ahaMoments")+"\nUnresolved: "+c.path("openQuestions")
            +"\nPolicy: "+POLICY+"; ~12 minutes; research required; no stage lock.";
        bounded(value,20,10000,"workspace brief"); return value;
    }
    static String sources(JsonNode c) {
        String v="Imported concept claims are provisional until Research Lock.\nSources: "+c.path("sources")
            +"\nAssumptions: "+c.path("assumptions"); bounded(v,1,12000,"sources"); return v;
    }
    static String hash(ObjectMapper mapper, JsonNode n) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(mapper.writeValueAsBytes(canonical(mapper,n))));
        } catch(Exception e){throw new IllegalStateException("Concept digest failed.",e);}
    }
    private static JsonNode canonical(ObjectMapper m,JsonNode n){
        if(n.isObject()){ObjectNode o=m.createObjectNode();TreeSet<String> keys=new TreeSet<>();
            n.fieldNames().forEachRemaining(keys::add); for(String k:keys)o.set(k,canonical(m,n.get(k)));return o;}
        if(n.isArray()){ArrayNode a=m.createArrayNode();n.forEach(v->a.add(canonical(m,v)));return a;}
        return n;
    }
    private static String normal(String s){return s.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");}
    static String bounded(String s,int min,int max,String field){
        if(s==null||s.strip().length()<min||s.length()>max)bad("Invalid "+field+" length.");
        if(s.matches("(?is).*data:[^\\s]*;base64,.*")||s.matches("(?s).*[A-Za-z0-9+/=_-]{512,}.*")
            ||s.matches("(?is).*-----BEGIN [A-Z ]*PRIVATE KEY-----.*"))bad("Media or credential-like text forbidden.");
        return s.strip();
    }
    private static String required(JsonNode c,String field,int max){
        if(!c.path(field).isTextual())bad("Required text: "+field);return bounded(c.path(field).asText(),1,max,field);
    }
    private static void keys(JsonNode c,Set<String> fields){
        if(!c.isObject())bad("Expected metadata object.");
        c.fieldNames().forEachRemaining(k->{if(!fields.contains(k))bad("Unknown concept field: "+k);});
    }
    private static JsonNode array(JsonNode c,String field,int min){
        JsonNode v=c.path(field);if(!v.isArray()||v.size()<min||v.size()>24)bad("Invalid array: "+field);return v;
    }
    private static void strings(JsonNode c,String field,int min){
        Set<String> seen=new HashSet<>();for(JsonNode n:array(c,field,min)){
            if(!n.isTextual()||!seen.add(normal(bounded(n.asText(),1,1800,field))))bad("Distinct text required: "+field);}
    }
    private static void inspect(JsonNode n,int depth){
        if(depth>8||n.isBinary()||n.isFloatingPointNumber())bad("Only bounded text metadata and integer scores allowed.");
        if(n.isTextual()){bounded(n.asText(),0,2400,"metadata text");}
        else if(n.isContainerNode()){
            if(n.size()>40)bad("Too many metadata fields.");
            n.forEach(v->inspect(v,depth+1));
        }
    }
    static void bad(String s){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,s);}
    static void conflict(String s){throw new ResponseStatusException(HttpStatus.CONFLICT,s);}
}
