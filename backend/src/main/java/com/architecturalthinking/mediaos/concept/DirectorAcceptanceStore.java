package com.architecturalthinking.mediaos.concept;

import com.architecturalthinking.mediaos.workflow.ProductionOverviewService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.*;
import java.util.function.Consumer;
import static com.architecturalthinking.mediaos.concept.DirectorAcceptanceContract.*;

/** Called only inside ConceptStudioService transactions. Reconstructs V133 from current DB evidence. */
public final class DirectorAcceptanceStore {
    private final JdbcClient jdbc;
    private final ObjectMapper json;
    private final FeedbackRevisionService packets;
    private final FeedbackAwareJson contract=new FeedbackAwareJson();
    private final boolean enabled;
    DirectorAcceptanceStore(JdbcClient jdbc,ObjectMapper json,Environment env){
        this.jdbc=jdbc;this.json=json;this.packets=new FeedbackRevisionService(jdbc,json,env);
        enabled=List.of("concept-studio","concept-director-feedback","concept-feedback-revision",
            "concept-feedback-aware-v2","concept-offline-draft-import","concept-director-acceptance")
            .stream().allMatch(flag->env.getProperty("mediaos."+flag+".enabled",Boolean.class,false));
    }
    public record ConceptPin(UUID id,String key,String hash,JsonNode payload){}
    public record Outstanding(Finding finding,JsonNode evidence,boolean editorialReviewPossible){}
    public record Decision(UUID id,UUID requestId,String requestHash,UUID conceptRevisionId,String conceptHash,
        String contextHash,String decision,String policyVersion,JsonNode data,String actor,UUID auditId,String createdAt){}
    public record View(UUID draftBatchId,UUID sourceBatchId,UUID packetId,int sourceRevision,String contextHash,
        List<ConceptPin> revised,JsonNode original,JsonNode feedback,JsonNode revisionMetadata,JsonNode qa,
        List<Outstanding> outstanding,boolean current,Decision decision,String provenance){}
    public record Command(UUID requestId,UUID conceptRevisionId,String expectedConceptHash,String expectedContextHash,
        String decision,String note,boolean confirmed,boolean mandatoryReviewed,boolean consequencesAcknowledged,
        List<Risk> overrides){}
    private record Offline(UUID source,UUID packet,int revision,UUID request,UUID target,UUID revisionRequest,UUID qaRequest,
        JsonNode identity,JsonNode evidence,String actor){}
    private record Batch(int revision,String topic,String origin,String policy){}
    private record Context(Offline offline,View view,boolean sourceCurrent){}
    private void enabled(){if(!enabled)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Director acceptance disabled.");}
    private Batch batch(UUID id,boolean lock){
        return jdbc.sql("select revision,topic,source_origin,policy_version from concept_batch where id=:id and project_id=:project"+(lock?" for update":""))
            .param("id",id).param("project",ProductionOverviewService.PROJECT_ID)
            .query((r,i)->new Batch(r.getInt(1),r.getString(2),r.getString(3),r.getString(4))).optional()
            .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Concept batch unavailable."));
    }
    private Optional<Offline> offline(UUID id){
        return jdbc.sql("select source_batch_id,packet_id,source_revision,request_id,target_run,revision_request,qa_request,identity_json::text,evidence::text,director_actor from concept_offline_draft_import where draft_batch_id=:id")
            .param("id",id).query((r,i)->new Offline(r.getObject(1,UUID.class),r.getObject(2,UUID.class),r.getInt(3),
                r.getObject(4,UUID.class),r.getObject(5,UUID.class),r.getObject(6,UUID.class),r.getObject(7,UUID.class),
                parse(r.getString(8)),parse(r.getString(9)),r.getString(10))).optional();
    }
    private Optional<Decision> decision(UUID id){
        return jdbc.sql("select * from concept_director_acceptance where draft_batch_id=:id").param("id",id)
            .query((r,i)->new Decision(r.getObject("id",UUID.class),r.getObject("request_id",UUID.class),r.getString("request_hash"),
                r.getObject("concept_revision_id",UUID.class),r.getString("concept_hash"),r.getString("context_hash"),
                r.getString("decision"),r.getString("policy_version"),parse(r.getString("decision_data")),r.getString("director_actor"),
                r.getObject("preflight_audit_id",UUID.class),r.getObject("created_at",java.time.OffsetDateTime.class).toString())).optional();
    }
    private boolean approved(UUID id){
        return jdbc.sql("select exists(select 1 from concept_approval where batch_id=:id)").param("id",id).query(Boolean.class).single();
    }
    private boolean newFeedback(UUID id){
        return jdbc.sql("select exists(select 1 from concept_director_feedback where batch_id=:id)").param("id",id).query(Boolean.class).single();
    }
    private void audit(UUID id){
        if(id==null||!jdbc.sql("select exists(select 1 from production_preflight_audit where id=:id and passed=true and episode_id=:ep)")
            .param("id",id).param("ep",ProductionOverviewService.EPISODE_ID).query(Boolean.class).single())
            ConceptContract.conflict("Audited Director preflight required.");
    }
    private Context load(UUID id,String actor,boolean lock){
        Batch draft=batch(id,lock);
        Offline o=offline(id).filter(v->actor.equals(v.actor())).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Offline draft not found."));
        if(id.equals(o.source()))ConceptContract.conflict("Cyclic offline provenance.");
        Batch source=batch(o.source(),lock);
        var p=packets.read(o.source(),o.packet());
        try{
            require(draft.revision()==1&&ConceptContract.POLICY.equals(draft.policy())&&ConceptContract.POLICY.equals(source.policy())
                &&p.sourceRevision()==o.revision()&&draft.topic().equals(p.input().path("topic").asText())
                &&draft.origin().equals(p.input().path("sourceOrigin").asText()));
            var identity=json.treeToValue(o.identity(),OfflineDraftIdentity.class);
            require(identity.requestId().equals(o.request())&&identity.targetRun().equals(o.target())
                &&identity.revisionRequest().equals(o.revisionRequest())&&identity.qaRequest().equals(o.qaRequest())&&p.sha256().equals(identity.packetHash()));
            var h=contract.input(p,o.target(),o.revisionRequest(),o.qaRequest());
            require(h.binding().inputSha256().equals(identity.inputHash()));
            var concepts=jdbc.sql("select id,concept_key,payload_hash,payload::text from concept_revision where batch_id=:id and batch_revision=1 order by concept_key")
                .param("id",id).query((r,i)->new ConceptPin(r.getObject(1,UUID.class),r.getString(2),r.getString(3),parse(r.getString(4)))).list();
            require(concepts.size()==3);
            for(int i=0;i<3;i++){var c=concepts.get(i);require(c.key().equals(String.valueOf((char)('A'+i)))&&c.hash().equals(ConceptContract.hash(json,c.payload())));}
            JsonNode e=o.evidence();
            require("OFFLINE_UNATTESTED_V2".equals(e.path("provenance").asText())&&e.path("advisoryOnly").isBoolean()&&e.path("advisoryOnly").asBoolean()
                &&falseValue(e,"deliveryVerified")&&falseValue(e,"reviewerIdentityVerified")&&falseValue(e,"approvalAuthorized")
                &&"NOT_APPROVED".equals(e.path("globalLearningStatus").asText())&&p.input().path("sourcePins").equals(e.path("sourcePins")));
            require(e.path("revisionMetadata").isObject()&&!e.path("revisionMetadata").has("concepts")&&e.path("qaDocument").isObject());
            ObjectNode revision=e.path("revisionMetadata").deepCopy();
            revision.set("concepts",json.valueToTree(concepts.stream().map(ConceptPin::payload).toList()));
            var v=contract.validate(h,revision.toString(),e.path("qaDocument").toString());
            require(identity.revisionHash().equals(v.revisionSha256())&&identity.qaHash().equals(v.qaSha256())
                &&json.valueToTree(v.verdict()).equals(e.path("verdict")));
            List<Outstanding> outstanding=new ArrayList<>();
            for(var review:v.reviews()){
                if("RESOLVED".equals(review.status()))continue;
                JsonNode feedback=null;
                for(JsonNode n:p.input().path("feedback"))if(review.feedbackId().toString().equals(n.path("id").asText()))feedback=n;
                require(feedback!=null);
                var proof=json.createObjectNode();proof.set("feedback",feedback);proof.set("review",json.valueToTree(review));
                var finding=new Finding("feedback:"+review.feedbackId(),review.path(),feedback.path("severity").asText(),review.status(),ConceptContract.hash(json,proof));
                outstanding.add(new Outstanding(finding,proof,canConsider(finding)));
            }
            for(var regression:v.regressions()){
                JsonNode proof=json.valueToTree(regression);String digest=ConceptContract.hash(json,proof);
                var finding=new Finding("regression:"+digest,regression.path(),regression.severity(),"REGRESSION",digest);
                outstanding.add(new Outstanding(finding,proof,canConsider(finding)));
            }
            var bound=json.createObjectNode().put("draft",id.toString()).put("source",o.source().toString()).put("packet",o.packet().toString()).put("policy",POLICY);
            bound.set("identity",o.identity());bound.set("evidence",e);bound.set("revised",json.valueToTree(concepts));
            String digest=ConceptContract.hash(json,bound);
            boolean sourceCurrent=source.revision()==o.revision()&&!approved(o.source())
                &&!jdbc.sql("""
                    select exists(select 1 from concept_offline_draft_import x join concept_approval a on a.batch_id=x.draft_batch_id
                    where x.source_batch_id=:source and x.draft_batch_id<>:id)
                    """).param("source",o.source()).param("id",id).query(Boolean.class).single();
            var view=new View(id,o.source(),o.packet(),o.revision(),digest,concepts,p.input().path("concepts"),p.input().path("feedback"),
                e.path("revisionMetadata"),e.path("qaDocument"),List.copyOf(outstanding),sourceCurrent&&!newFeedback(id),
                decision(id).orElse(null),"OFFLINE_UNATTESTED_V2");
            return new Context(o,view,sourceCurrent);
        }catch(IOException|IllegalArgumentException invalid){throw new ResponseStatusException(HttpStatus.CONFLICT,"Offline acceptance evidence mismatch.");}
    }
    private void lineage(Context c,String actor,Consumer<UUID> verifiedV1){
        Set<UUID> seen=new HashSet<>();seen.add(c.view().draftBatchId());
        requireCurrent(c.view().current());
        UUID source=c.offline().source();
        for(int i=0;i<20;i++){
            requireCurrent(seen.add(source));verifiedV1.accept(source);
            if(offline(source).isEmpty())return;
            Context ancestor=load(source,actor,true);
            requireCurrent(ancestor.sourceCurrent());
            source=ancestor.offline().source();
        }
        ConceptContract.conflict("Offline ancestry limit reached.");
    }
    View view(UUID id,String actor){enabled();return load(id,actor,false).view();}
    Decision decide(UUID id,Command c,UUID auditId,String actor,Consumer<UUID> verifiedV1){
        enabled();audit(auditId);batch(id,true);
        if(c==null||c.requestId()==null||c.conceptRevisionId()==null||c.overrides()==null||c.overrides().size()>110)
            ConceptContract.bad("Exact Director decision required.");
        ConceptContract.bounded(c.note(),10,2000,"Director decision note");
        for(var risk:c.overrides())if(risk==null)ConceptContract.bad("Invalid override.");else ConceptContract.bounded(risk.justification(),30,2000,"override justification");
        String requestHash=ConceptContract.hash(json,json.valueToTree(c));
        var existing=decision(id);
        if(existing.isPresent()){
            var old=existing.get();
            if(actor.equals(old.actor())&&c.requestId().equals(old.requestId())&&requestHash.equals(old.requestHash()))return old;
            ConceptContract.conflict("This draft already has a terminal Director decision.");
        }
        Context ctx=load(id,actor,true);View v=ctx.view();
        ConceptPin selected=selected(v,c.conceptRevisionId(),c.expectedConceptHash());
        if(!v.contextHash().equals(c.expectedContextHash())||approved(id))ConceptContract.conflict("Exact unapproved draft context required.");
        boolean reject="REJECTED".equals(c.decision());
        if(!reject)lineage(ctx,actor,verifiedV1);
        try{DirectorAcceptanceContract.decide(c.decision(),v.qa().path("recommendation").asText(),
            v.outstanding().stream().map(Outstanding::finding).toList(),c.overrides(),v.current()&&c.mandatoryReviewed(),
            c.confirmed(),c.consequencesAcknowledged(),c.note());}
        catch(IllegalArgumentException invalid){throw new ResponseStatusException(HttpStatus.CONFLICT,"Director acceptance policy conditions not met.");}
        var data=json.createObjectNode().put("provenance","OFFLINE_UNATTESTED_V2").put("globalLearningStatus","NOT_APPROVED")
            .put("qaRecommendation",v.qa().path("recommendation").asText()).put("sourceBatchId",v.sourceBatchId().toString())
            .put("packetId",v.packetId().toString()).put("sourceRevision",v.sourceRevision()).put("note",c.note())
            .put("confirmed",c.confirmed()).put("mandatoryReviewed",c.mandatoryReviewed()).put("consequencesAcknowledged",c.consequencesAcknowledged());
        data.set("identity",ctx.offline().identity());
        var records=data.putArray("overrides");for(var r:c.overrides()){var n=json.valueToTree(r);((ObjectNode)n).put("disposition","ACCEPTED_RISK");records.add(n);}
        int inserted=jdbc.sql("""
            insert into concept_director_acceptance(draft_batch_id,id,request_id,request_hash,concept_revision_id,concept_hash,context_hash,
                decision,policy_version,decision_data,director_actor,preflight_audit_id)
            values(:draft,:id,:request,:requestHash,:concept,:hash,:context,:decision,:policy,cast(:data as jsonb),:actor,:audit)
            on conflict do nothing
            """).param("draft",id).param("id",UUID.randomUUID()).param("request",c.requestId()).param("requestHash",requestHash)
            .param("concept",selected.id()).param("hash",selected.hash()).param("context",v.contextHash()).param("decision",c.decision())
            .param("policy",POLICY).param("data",data.toString()).param("actor",actor).param("audit",auditId).update();
        if(inserted!=1)ConceptContract.conflict("Director decision identity conflict.");
        return decision(id).orElseThrow();
    }
    void requireApproval(UUID id,ConceptContract.ApprovalInput input,UUID auditId,String actor,Consumer<UUID> verifiedV1){
        if(!enabled||input==null)ConceptContract.conflict("Offline unattested draft is review-only; separate acceptance required before episode approval.");
        audit(auditId);
        Context ctx=load(id,actor,true);View v=ctx.view();lineage(ctx,actor,verifiedV1);
        Decision d=v.decision();
        if(d==null||!actor.equals(d.actor())||!POLICY.equals(d.policyVersion())||!v.contextHash().equals(d.contextHash())
            ||!d.conceptRevisionId().equals(input.conceptRevisionId())||!d.conceptHash().equals(input.expectedHash())
            ||!Set.of("ACCEPTED_STANDARD","ACCEPTED_WITH_OVERRIDE").contains(d.decision()))
            ConceptContract.conflict("Current exact Director acceptance required for episode approval.");
        selected(v,input.conceptRevisionId(),input.expectedHash());
        try{
            List<Risk> risks=new ArrayList<>();for(JsonNode n:d.data().path("overrides")){
                require(n.isObject()&&"ACCEPTED_RISK".equals(n.path("disposition").asText()));
                ObjectNode risk=n.deepCopy();risk.remove("disposition");risks.add(json.treeToValue(risk,Risk.class));
            }
            require(d.data().path("overrides").isArray()&&ctx.offline().identity().equals(d.data().path("identity"))&&"OFFLINE_UNATTESTED_V2".equals(d.data().path("provenance"))
                &&"NOT_APPROVED".equals(d.data().path("globalLearningStatus"))&&v.qa().path("recommendation").equals(d.data().path("qaRecommendation")));
            var command=new Command(d.requestId(),d.conceptRevisionId(),d.conceptHash(),d.contextHash(),d.decision(),
                d.data().path("note").asText(),d.data().path("confirmed").asBoolean(false),d.data().path("mandatoryReviewed").asBoolean(false),
                d.data().path("consequencesAcknowledged").asBoolean(false),risks);
            require(d.requestHash().equals(ConceptContract.hash(json,json.valueToTree(command))));
            DirectorAcceptanceContract.decide(d.decision(),v.qa().path("recommendation").asText(),
                v.outstanding().stream().map(Outstanding::finding).toList(),risks,v.current()&&d.data().path("mandatoryReviewed").asBoolean(false),
                d.data().path("confirmed").asBoolean(false),d.data().path("consequencesAcknowledged").asBoolean(false),d.data().path("note").asText());
        }catch(IOException|IllegalArgumentException invalid){ConceptContract.conflict("Stored Director acceptance no longer satisfies policy.");}
    }
    private ConceptPin selected(View v,UUID id,String hash){
        return v.revised().stream().filter(c->c.id().equals(id)&&c.hash().equals(hash)).findFirst()
            .orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,"Exact selected concept identity required."));
    }
    private JsonNode parse(String v){try{return json.readTree(v);}catch(IOException invalid){throw new IllegalStateException("Invalid stored metadata.",invalid);}}
    private static boolean falseValue(JsonNode n,String key){return n.path(key).isBoolean()&&!n.path(key).asBoolean();}
    private static void require(boolean b){if(!b)throw new IllegalArgumentException("Invalid offline evidence");}
    private static void requireCurrent(boolean b){if(!b)ConceptContract.conflict("Source ancestry is stale, conflicting or has new feedback.");}
}
