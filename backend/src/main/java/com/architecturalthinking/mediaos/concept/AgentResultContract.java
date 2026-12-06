package com.architecturalthinking.mediaos.concept;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.core.JsonParser;
import java.io.IOException;
import java.util.*;
import java.util.regex.Pattern;

/** Pure, fail-closed pilot contract validation; no network, database, approval or dispatch. */
public final class AgentResultContract {
    private AgentResultContract() {}
    private static final Map<String,Integer> RUBRIC = Map.of(
        "storytellingHook",20,"technicalAccuracy",20,"architecturalDepth",15,
        "visualStorytelling",15,"audienceRetention",10,"originality",10,
        "shortsPotential",5,"productionFeasibility",5);
    private static final Set<String> RECOMMENDATIONS = Set.of("PASS_ADVISORY","REVISION_REQUIRED","BLOCKED");
    private static final Set<String> SEVERITIES = Set.of("BLOCKER","MAJOR","MINOR");
    private static final Pattern PATH = Pattern.compile("payload(?:\\.[A-Za-z][A-Za-z0-9_]*|\\[(?:0|[1-9][0-9]{0,2})\\])+");
    public record Input(AgentArtifactPin pin, String requestId, byte[] bytes) {}
    public record PolicyPins(String knowledgeCommit, String contractCommit, String packCommit) {
        public PolicyPins {
            for (String p : List.of(knowledgeCommit,contractCommit,packCommit))
                require(p.matches("[0-9a-f]{40}"),"Invalid trusted policy pin");
        }
    }
    public record Evidence(Map<String,String> sha256, int changedPaths, int findings, int lessons,
                           String recommendation) {
        public Evidence(Map<String,String> sha256, int changedPaths, int findings, int lessons) {
            this(sha256, changedPaths, findings, lessons, null);
        }
    }

    /** Validates exact input bytes against externally trusted pins before parsing. */
    public static Evidence validateChain(PolicyPins policy, Input original, Input review,
                                         Input revision, Input reevaluation) throws IOException {
        return validatePrefix(policy,List.of(original,review,revision,reevaluation));
    }

    /** Validate a completed prefix in order: original, review, revision, re-evaluation. */
    public static Evidence validatePrefix(PolicyPins policy, List<Input> supplied) throws IOException {
        Objects.requireNonNull(policy);
        List<Input> inputs=List.copyOf(supplied);
        require(!inputs.isEmpty()&&inputs.size()<=4,"Invalid artifact chain length");
        require(inputs.stream().map(Input::requestId).distinct().count()==inputs.size(),"Duplicate request IDs");
        require(inputs.stream().map(Input::pin).distinct().count()==inputs.size(),"Duplicate artifact pins");
        ObjectMapper mapper=new ObjectMapper()
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        Map<String,String> hashes=new LinkedHashMap<>();
        List<JsonNode> nodes=new ArrayList<>();
        for(Input in:inputs) {
            require(in.requestId()!=null && in.requestId().matches("[A-Za-z0-9_-]{1,100}"),"Invalid expected request");
            byte[] bytes=in.bytes().clone();
            hashes.put(in.requestId(),in.pin().verify(bytes));
            JsonNode n=mapper.readTree(bytes);
            inspect(n,0);
            nodes.add(n);
        }
        JsonNode v1=nodes.get(0);
        fields(v1,"requestId operation status knowledgeCommit contractCommit payload");
        request(v1,inputs.get(0),policy,"GENERATE_CONCEPTS",true,false);
        batch(v1.get("payload"));
        if(inputs.size()==1)return new Evidence(Map.copyOf(hashes),0,0,0);
        JsonNode qa=nodes.get(1);
        Map<String,JsonNode> findings=review(qa,inputs.get(1),inputs.get(0),policy,v1);
        if(inputs.size()==2)return new Evidence(Map.copyOf(hashes),0,findings.size(),0,qa.path("recommendation").textValue());
        JsonNode v2=nodes.get(2);
        Set<String> changes=revision(v2,inputs.get(2),inputs.get(0),inputs.get(1),policy,v1,qa,findings);
        int lessons=0;
        for(JsonNode j:v2.get("correctionJournal"))if(!j.get("proposedLearning").isNull())lessons++;
        if(inputs.size()==4)lessons=reevaluation(nodes.get(3),inputs.get(3),inputs.get(0),inputs.get(1),inputs.get(2),policy,v1,qa,v2,findings);
        String recommendation = inputs.size()==4 ? nodes.get(3).path("recommendation").textValue() : null;
        return new Evidence(Map.copyOf(hashes),changes.size(),findings.size(),lessons,recommendation);
    }

    private static Map<String,JsonNode> review(JsonNode q,Input input,Input original,PolicyPins p,JsonNode v1) {
        fields(q,"schemaVersion requestId inputArtifact knowledgeCommit contractCommit packCommit validationStatus concepts batchFindings recommendation unresolvedClaims");
        request(q,input,p,null,false,true);
        same(q,"schemaVersion","mediaos.concept-review.v1");
        pin(q.get("inputArtifact"),original.pin());
        same(q,"validationStatus","NOT_RUN");
        enumeration(q,"recommendation",RECOMMENDATIONS);
        List<JsonNode> cs=array(q,"concepts",3,3);
        Map<String,JsonNode> findings=new LinkedHashMap<>();
        for(int i=0;i<3;i++) {
            JsonNode c=cs.get(i);
            fields(c,"index title seriesRole dimensions total rationale findings");
            identity(c,v1,i);
            score(c);
            for(JsonNode f:array(c,"findings",0,128)) addFinding(findings,f,v1);
        }
        for(JsonNode f:array(q,"batchFindings",0,128)) addFinding(findings,f,v1);
        textArray(q,"unresolvedClaims",0,128);
        require(!findings.isEmpty(),"Empty review findings");
        return findings;
    }

    private static Set<String> revision(JsonNode v,Input input,Input original,Input review,PolicyPins p,
                                         JsonNode v1,JsonNode qa,Map<String,JsonNode> findings) {
        fields(v,"schemaVersion requestId operation status knowledgeCommit contractCommit packCommit sourceArtifact reviewArtifact sourceRevision targetRevision validationStatus payload correctionJournal unresolvedClaims");
        request(v,input,p,"REVISE_CONCEPTS",true,true);
        same(v,"schemaVersion","mediaos.concept-revision.v1");
        same(v,"validationStatus","NOT_RUN");
        pin(v.get("sourceArtifact"),original.pin()); pin(v.get("reviewArtifact"),review.pin());
        require(integer(v,"sourceRevision",1,1)==1 && integer(v,"targetRevision",2,2)==2,"Invalid revision");
        batch(v.get("payload"));
        for(String f:List.of("topic","sourceOrigin"))
            require(v1.path("payload").path(f).equals(v.path("payload").path(f)),"Batch identity changed");
        for(int i=0;i<3;i++) {
            JsonNode a=concept(v1,i),b=concept(v,i);
            for(String f:List.of("title","seriesRole","schemaVersion","channelKey","policyReference","targetDurationSeconds","scores","sources"))
                require(a.path(f).equals(b.path(f)),"Protected pilot field changed");
        }
        require(v.get("unresolvedClaims").equals(qa.get("unresolvedClaims")),"Research gaps changed");
        Set<String> actual=new LinkedHashSet<>();
        diff(v1.get("payload"),v.get("payload"),"payload",actual);
        Set<String> seen=new HashSet<>(),logged=new HashSet<>();
        for(JsonNode j:array(v,"correctionJournal",findings.size(),findings.size())) {
            fields(j,"findingId originalFieldPath disposition reason changedPaths verificationStatus globalLearningStatus scope proposedLearning");
            String id=txt(j,"findingId",100);
            require(seen.add(id)&&findings.containsKey(id),"Unknown or duplicate journal finding");
            require(txt(j,"originalFieldPath",300).equals(txt(findings.get(id),"fieldPath",300)),"Journal path mismatch");
            String state=enumeration(j,"disposition",Set.of("CHANGED","RETAINED","DEFERRED"));
            txt(j,"reason",4000);
            same(j,"verificationStatus","PENDING_QA"); same(j,"globalLearningStatus","NOT_APPROVED");
            enumeration(j,"scope",Set.of("CONCEPT","BATCH"));
            if(!j.get("proposedLearning").isNull()) txt(j,"proposedLearning",4000);
            List<String> paths=textArray(j,"changedPaths",0,128);
            require(state.equals("CHANGED")==!paths.isEmpty(),"Journal disposition mismatch");
            for(String path:paths) {
                require(actual.contains(path),"Journal claims nonexistent change");
                logged.add(path);
            }
        }
        require(seen.equals(findings.keySet())&&logged.equals(actual),"Untracked change or missing finding");
        return actual;
    }

    private static int reevaluation(JsonNode r,Input input,Input original,Input review,Input revision,
                                    PolicyPins p,JsonNode v1,JsonNode qa,JsonNode v2,Map<String,JsonNode> findings) {
        fields(r,"schemaVersion requestId operation status knowledgeCommit contractCommit packCommit sourceArtifact reviewArtifact revisionArtifact validationStatus scoringProtocol concepts findingReviews regressions learningReviews sourceChecks unresolvedClaims comparison recommendation");
        request(r,input,p,"REEVALUATE_CONCEPTS",true,true);
        same(r,"schemaVersion","mediaos.concept-reevaluation.v1");
        same(r,"validationStatus","NOT_RUN");
        pin(r.get("sourceArtifact"),original.pin()); pin(r.get("reviewArtifact"),review.pin()); pin(r.get("revisionArtifact"),revision.pin());
        txt(r,"scoringProtocol",4000); enumeration(r,"recommendation",RECOMMENDATIONS);
        int baseline=0,revised=0;
        List<JsonNode> cs=array(r,"concepts",3,3);
        for(int i=0;i<3;i++) {
            JsonNode c=cs.get(i);
            fields(c,"index title seriesRole dimensions rationale total baselineTotal delta");
            identity(c,v2,i);
            int next=score(c),old=integer(qa.path("concepts").get(i),"total",0,100);
            require(integer(c,"baselineTotal",0,100)==old&&integer(c,"delta",-100,100)==next-old,"Incorrect score delta");
            baseline+=old; revised+=next;
        }
        JsonNode comparison=r.get("comparison");
        fields(comparison,"baselineTotal revisedTotal delta baselineAverage revisedAverage summary");
        require(integer(comparison,"baselineTotal",0,300)==baseline
            && integer(comparison,"revisedTotal",0,300)==revised
            && integer(comparison,"delta",-300,300)==revised-baseline,"Incorrect aggregate");
        average(comparison,"baselineAverage",baseline); average(comparison,"revisedAverage",revised);
        txt(comparison,"summary",4000);
        Set<String> seen=new HashSet<>();
        for(JsonNode f:array(r,"findingReviews",findings.size(),findings.size())) {
            fields(f,"findingId fieldPath status evidence nextAction");
            String id=txt(f,"findingId",100),path=txt(f,"fieldPath",300);
            require(seen.add(id)&&findings.containsKey(id)&&path.equals(txt(findings.get(id),"fieldPath",300)),"Finding identity mismatch");
            resolve(v2,path);
            enumeration(f,"status",Set.of("RESOLVED","PARTIAL","UNRESOLVED","RETAINED","DEFERRED"));
            txt(f,"evidence",4000); txt(f,"nextAction",4000);
        }
        require(seen.equals(findings.keySet()),"Missing reviewed finding");
        Map<String,JsonNode> regressions=new HashMap<>();
        for(JsonNode f:array(r,"regressions",0,128)) addFinding(regressions,f,v2);
        Map<String,String> lessons=new HashMap<>();
        for(JsonNode j:v2.get("correctionJournal"))
            if(!j.get("proposedLearning").isNull()) lessons.put(j.get("findingId").textValue(),j.get("proposedLearning").textValue());
        seen.clear();
        for(JsonNode l:array(r,"learningReviews",lessons.size(),lessons.size())) {
            fields(l,"findingId proposedLearning recommendation reason regressionCheck globalLearningStatus");
            String id=txt(l,"findingId",100);
            require(seen.add(id)&&lessons.containsKey(id)&&lessons.get(id).equals(txt(l,"proposedLearning",4000)),"Learning lineage mismatch");
            enumeration(l,"recommendation",Set.of("ACCEPT_CANDIDATE","REFINE","REJECT"));
            same(l,"globalLearningStatus","NOT_APPROVED");
            txt(l,"reason",4000); txt(l,"regressionCheck",4000);
        }
        require(seen.equals(lessons.keySet()),"Missing learning review");
        Set<String> expectedSources=new HashSet<>(),actualSources=new HashSet<>();
        for(int i=0;i<3;i++) for(int j=0;j<concept(v2,i).get("sources").size();j++)
            expectedSources.add("payload.concepts["+i+"].sources["+j+"]");
        for(JsonNode s:array(r,"sourceChecks",expectedSources.size(),expectedSources.size())) {
            fields(s,"fieldPath reference claim status evidence");
            String path=txt(s,"fieldPath",300);
            require(expectedSources.contains(path)&&actualSources.add(path),"Unexpected or duplicate source");
            JsonNode source=resolve(v2,path);
            require(txt(s,"reference",1800).equals(txt(source,"reference",1800))
                && txt(s,"claim",1200).equals(txt(source,"claim",1200)),"Source lineage mismatch");
            enumeration(s,"status",Set.of("VERIFIED","PARTIAL","UNVERIFIED","CONTRADICTED"));
            txt(s,"evidence",4000);
        }
        require(expectedSources.equals(actualSources),"Missing source check");
        require(r.get("unresolvedClaims").equals(v2.get("unresolvedClaims")),"Research gaps changed");
        return lessons.size();
    }

    private static void batch(JsonNode p) {
        fields(p,"topic sourceOrigin concepts");
        List<JsonNode> cs=array(p,"concepts",3,3);
        // Actual existing Java validator, not a copied implementation.
        ConceptContract.validateBatch(txt(p,"topic",260),txt(p,"sourceOrigin",24),cs);
        Set<String> roles=new HashSet<>();
        for(JsonNode c:cs) {
            require(roles.add(txt(c,"seriesRole",20)),"Duplicate pilot role");
            array(c,"storyOutline",12,12);
        }
    }

    private static void request(JsonNode n,Input in,PolicyPins p,String operation,boolean status,boolean pack) {
        same(n,"requestId",in.requestId()); same(n,"knowledgeCommit",p.knowledgeCommit());
        same(n,"contractCommit",p.contractCommit());
        if(pack) same(n,"packCommit",p.packCommit());
        if(operation!=null) same(n,"operation",operation);
        if(status) same(n,"status","SUCCESS");
    }
    private static void pin(JsonNode n,AgentArtifactPin expected) {
        fields(n,"repository commit path blob");
        same(n,"repository",expected.repository()); same(n,"commit",expected.commit());
        same(n,"path",expected.path()); same(n,"blob",expected.blob());
    }
    private static JsonNode concept(JsonNode n,int i){return n.path("payload").path("concepts").get(i);}
    private static void identity(JsonNode c,JsonNode payload,int i) {
        require(integer(c,"index",0,2)==i,"Concept order mismatch");
        same(c,"title",txt(concept(payload,i),"title",260));
        same(c,"seriesRole",txt(concept(payload,i),"seriesRole",20));
    }
    private static int score(JsonNode c) {
        JsonNode d=c.get("dimensions"),r=c.get("rationale");
        fields(d,String.join(" ",RUBRIC.keySet())); fields(r,String.join(" ",RUBRIC.keySet()));
        int sum=0;
        for(var e:RUBRIC.entrySet()) {sum+=integer(d,e.getKey(),0,e.getValue());txt(r,e.getKey(),4000);}
        require(integer(c,"total",0,100)==sum,"Incorrect rubric sum");
        return sum;
    }
    private static void average(JsonNode n,String key,int total) {
        JsonNode v=n.get(key);
        require(v!=null&&v.isNumber()&&Double.isFinite(v.doubleValue())
            && java.math.BigDecimal.valueOf(Math.round(total*100.0/3)/100.0).compareTo(v.decimalValue())==0,"Incorrect average");
    }
    private static void addFinding(Map<String,JsonNode> findings,JsonNode f,JsonNode payload) {
        fields(f,"id severity fieldPath evidence correction");
        String id=txt(f,"id",100);
        require(findings.putIfAbsent(id,f)==null,"Duplicate finding");
        enumeration(f,"severity",SEVERITIES);
        resolve(payload,txt(f,"fieldPath",300)); txt(f,"evidence",4000); txt(f,"correction",4000);
    }
    private static JsonNode resolve(JsonNode root,String path) {
        require(PATH.matcher(path).matches(),"Invalid field path");
        JsonNode n=root;
        for(String s:path.replaceAll("\\[([0-9]+)\\]",".$1").split("\\.")) {
            n=n.isArray()? (s.matches("[0-9]+")?n.path(Integer.parseInt(s)):com.fasterxml.jackson.databind.node.MissingNode.getInstance()):n.path(s);
            require(!n.isMissingNode(),"Nonexistent field path");
        }
        return n;
    }
    private static void diff(JsonNode a,JsonNode b,String p,Set<String> out) {
        if(Objects.equals(a,b))return;
        if(a!=null&&b!=null&&a.isObject()&&b.isObject()){
            Set<String> keys=new TreeSet<>();a.fieldNames().forEachRemaining(keys::add);b.fieldNames().forEachRemaining(keys::add);
            for(String k:keys)diff(a.get(k),b.get(k),p+"."+k,out);
        } else if(a!=null&&b!=null&&a.isArray()&&b.isArray()&&a.size()==b.size()) {
            for(int i=0;i<a.size();i++)diff(a.get(i),b.get(i),p+"["+i+"]",out);
        } else {require(PATH.matcher(p).matches(),"Unsupported change path");out.add(p);}
    }
    private static void inspect(JsonNode n,int depth) {
        require(n!=null&&depth<=16,"Artifact nesting limit");
        if(n.isTextual()) {require(n.textValue().length()<=4000&&!n.textValue().matches("(?is).*data:[^\\s]*;base64,.*")&&!n.textValue().matches("(?s).*[A-Za-z0-9+/=_-]{512,}.*")&&!n.textValue().matches("(?is).*-----BEGIN [A-Z ]*PRIVATE KEY-----.*"),"Invalid artifact text");}
        if(n.isContainerNode()){require(n.size()<=256,"Artifact container limit");n.forEach(v->inspect(v,depth+1));}
    }
    private static void fields(JsonNode n,String names) {
        require(n!=null&&n.isObject(),"Expected object");
        Set<String> actual=new HashSet<>();n.fieldNames().forEachRemaining(actual::add);
        require(actual.equals(Set.of(names.split(" "))),"Unexpected or missing fields");
    }
    private static String txt(JsonNode n,String key,int max) {
        JsonNode v=n.get(key);
        require(v!=null&&v.isTextual()&&!v.textValue().isBlank()&&v.textValue().length()<=max,"Invalid required text");
        return v.textValue();
    }
    private static void same(JsonNode n,String k,String expected){require(txt(n,k,4000).equals(expected),"Unexpected "+k);}
    private static String enumeration(JsonNode n,String k,Set<String> allowed){String v=txt(n,k,100);require(allowed.contains(v),"Invalid enum "+k);return v;}
    private static int integer(JsonNode n,String k,int min,int max){JsonNode v=n.get(k);require(v!=null&&v.isIntegralNumber()&&v.canConvertToInt()&&v.intValue()>=min&&v.intValue()<=max,"Invalid integer "+k);return v.intValue();}
    private static List<JsonNode> array(JsonNode n,String k,int min,int max) {
        JsonNode v=n.get(k);require(v!=null&&v.isArray()&&v.size()>=min&&v.size()<=max,"Invalid array "+k);
        List<JsonNode> list=new ArrayList<>();v.forEach(list::add);return list;
    }
    private static List<String> textArray(JsonNode n,String k,int min,int max) {
        List<String> result=new ArrayList<>();
        for(JsonNode v:array(n,k,min,max)){require(v.isTextual()&&!v.textValue().isBlank()&&v.textValue().length()<=4000,"Invalid array text");result.add(v.textValue());}
        require(new HashSet<>(result).size()==result.size(),"Duplicate array text");return result;
    }
    private static void require(boolean valid,String message){if(!valid)throw new IllegalArgumentException(message);}
}
