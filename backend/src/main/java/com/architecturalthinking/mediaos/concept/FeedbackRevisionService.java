package com.architecturalthinking.mediaos.concept;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.workflow.ProductionOverviewService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static com.architecturalthinking.mediaos.concept.FeedbackRevisionContract.*;

/** Local business handoff only. Never stages a manifest, dispatches, approves or promotes learning. */
@Service
public class FeedbackRevisionService {
    private final JdbcClient jdbc;
    private final ObjectMapper json;
    private final boolean enabled;
    public FeedbackRevisionService(JdbcClient jdbc,ObjectMapper json,Environment env){
        this.jdbc=jdbc;this.json=json;
        enabled=env.getProperty("mediaos.concept-studio.enabled",Boolean.class,false)
            && env.getProperty("mediaos.concept-director-feedback.enabled",Boolean.class,false)
            && env.getProperty("mediaos.concept-feedback-revision.enabled",Boolean.class,false);
    }
    public record Seal(UUID requestId,int expectedRevision,List<UUID> feedbackIds) {}
    public record Packet(UUID packetId,UUID sourceBatch,int sourceRevision,UUID sourceAgentRun,
                         String sha256,JsonNode input,JsonNode linkedEvidence) {}
    public record Summary(UUID packetId,int sourceRevision,String sha256) {}
    private record Batch(int revision,String topic,String origin) {}
    private record Stored(UUID id,int revision,List<UUID> ids,String hash,String actor) {}
    private record Source(UUID id,String key,String hash,JsonNode payload) {}
    private record TaskPin(UUID requestId,String operation,String hash) {}

    private String actor(){
        String a=DirectorIdentity.requireDirector().auditName();
        if(!enabled)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Feedback revision is disabled.");
        return a;
    }
    private Batch batch(UUID id,boolean lock){
        return jdbc.sql("select revision,topic,source_origin from concept_batch where id=:id and project_id=:project"+(lock?" for update":""))
            .param("id",id).param("project",ProductionOverviewService.PROJECT_ID)
            .query((r,i)->new Batch(r.getInt("revision"),r.getString("topic"),r.getString("source_origin"))).optional()
            .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Concept batch not found."));
    }
    private void writeGate(UUID batch,UUID audit){
        if(audit==null||!jdbc.sql("select exists(select 1 from production_preflight_audit where id=:id and passed=true and episode_id=:ep)")
            .param("id",audit).param("ep",ProductionOverviewService.EPISODE_ID).query(Boolean.class).single())
            ConceptContract.conflict("Audited Director preflight required.");
        if(jdbc.sql("select exists(select 1 from concept_approval where batch_id=:id)").param("id",batch).query(Boolean.class).single())
            ConceptContract.conflict("Approved batch is read-only.");
    }
    private JsonNode parse(String v){
        try{return json.readTree(v);}catch(Exception e){throw new IllegalStateException("Invalid stored metadata.",e);}
    }
    private List<UUID> ids(String raw){
        List<UUID> out=new ArrayList<>();parse(raw).forEach(n->out.add(UUID.fromString(n.asText())));return canonicalIds(out);
    }
    private Optional<Stored> stored(UUID batch,UUID packet){
        return jdbc.sql("select id,source_revision,feedback_ids::text,packet_sha256,actor from concept_feedback_revision_packet where batch_id=:batch and id=:id")
            .param("batch",batch).param("id",packet).query((r,i)->new Stored(r.getObject("id",UUID.class),
                r.getInt("source_revision"),ids(r.getString("feedback_ids")),r.getString("packet_sha256"),r.getString("actor"))).optional();
    }
    private Stored owned(UUID batch,UUID id,String actor){
        return stored(batch,id).filter(s->s.actor().equals(actor))
            .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Feedback packet not found."));
    }
    private Packet rebuild(UUID batchId,Batch batch,Stored s,boolean verifyHash){
        var source=jdbc.sql("select id,concept_key,payload_hash,payload::text from concept_revision where batch_id=:batch and batch_revision=:rev order by concept_key")
            .param("batch",batchId).param("rev",s.revision()).query((r,i)->new Source(r.getObject("id",UUID.class),r.getString("concept_key"),
                r.getString("payload_hash"),parse(r.getString("payload")))).list();
        if(source.size()!=3)ConceptContract.conflict("Exact original concept revision required.");
        var input=json.createObjectNode().put("schemaVersion","mediaos.director-feedback-input.v1")
            .put("packetId",s.id().toString()).put("sourceBatch",batchId.toString()).put("sourceRevision",s.revision())
            .put("topic",batch.topic()).put("sourceOrigin",batch.origin()).put("advisoryOnly",true);
        UUID sourceRun=jdbc.sql("select agent_batch_id from concept_agent_import where concept_batch_id=:batch")
            .param("batch",batchId).query(UUID.class).optional().orElse(null);
        if(sourceRun==null)input.putNull("sourceAgentRun");else input.put("sourceAgentRun",sourceRun.toString());
        var concepts=input.putArray("concepts");
        var pins=input.putArray("sourcePins");
        for(int i=0;i<3;i++){
            Source r=source.get(i);
            if(!r.key().equals(String.valueOf((char)('A'+i)))||!r.hash().equals(ConceptContract.hash(json,r.payload())))
                ConceptContract.conflict("Source concept identity changed.");
            concepts.add(r.payload());pins.addObject().put("conceptRevisionId",r.id().toString()).put("conceptKey",r.key()).put("sha256",r.hash());
        }
        var entries=input.putArray("feedback");
        for(UUID id:s.ids()){
            var row=jdbc.sql("select concept_revision_id,revision_number,concept_key,concept_hash,field_name,severity,evidence,correction,actor from concept_director_feedback where batch_id=:batch and id=:id")
                .param("batch",batchId).param("id",id).query((r,i)->{
                    var n=json.createObjectNode().put("id",id.toString()).put("conceptRevisionId",r.getObject("concept_revision_id",UUID.class).toString())
                        .put("revision",r.getInt("revision_number")).put("conceptKey",r.getString("concept_key")).put("sha256",r.getString("concept_hash"))
                        .put("field",r.getString("field_name")).put("severity",r.getString("severity")).put("evidence",r.getString("evidence"))
                        .put("correction",r.getString("correction")).put("actor",r.getString("actor"));
                    return n;
                }).optional().orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,"Feedback identity missing."));
            var key=row.path("conceptKey").asText();
            Source r=source.stream().filter(v->v.key().equals(key)).findFirst().orElseThrow();
            if(row.path("revision").asInt()!=s.revision()||!r.id().toString().equals(row.path("conceptRevisionId").asText())
                ||!r.hash().equals(row.path("sha256").asText())||!s.actor().equals(row.path("actor").asText())
                ||!DirectorFeedbackContract.FIELDS.contains(row.path("field").asText())||!r.payload().has(row.path("field").asText()))
                ConceptContract.conflict("Feedback is not pinned to the original source revision and actor.");
            entries.add(row);
        }
        String digest=ConceptContract.hash(json,input);
        if(verifyHash&&!digest.equals(s.hash()))ConceptContract.conflict("Feedback packet identity changed.");
        var link=jdbc.sql("select evidence::text from concept_feedback_revision_link where batch_id=:batch and packet_id=:id")
            .param("batch",batchId).param("id",s.id()).query(String.class).optional().map(this::parse).orElse(null);
        return new Packet(s.id(),batchId,s.revision(),sourceRun,digest,input,link);
    }
    @Transactional(readOnly=true,isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public List<Summary> list(UUID batchId){
        String actor=actor();batch(batchId,false);
        return jdbc.sql("select id,source_revision,packet_sha256 from concept_feedback_revision_packet where batch_id=:batch and actor=:actor order by created_at desc,id limit 100")
            .param("batch",batchId).param("actor",actor).query((r,i)->new Summary(r.getObject("id",UUID.class),r.getInt("source_revision"),r.getString("packet_sha256"))).list();
    }
    @Transactional(readOnly=true,isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public Packet read(UUID batchId,UUID packet){
        String actor=actor();return rebuild(batchId,batch(batchId,false),owned(batchId,packet,actor),true);
    }
    @Transactional
    public Packet seal(UUID batchId,Seal input,UUID audit){
        String actor=actor();
        if(input==null||input.requestId()==null||input.expectedRevision()<1||input.expectedRevision()>20)ConceptContract.bad("Exact source revision and request required.");
        List<UUID> selected;
        try{selected=canonicalIds(input.feedbackIds());}catch(IllegalArgumentException e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,e.getMessage());}
        Batch b=batch(batchId,true);
        var old=stored(batchId,input.requestId());
        if(old.isPresent()){
            var s=old.get();
            if(!s.actor().equals(actor)||s.revision()!=input.expectedRevision()||!s.ids().equals(selected))
                ConceptContract.conflict("Feedback packet request conflict.");
            return rebuild(batchId,b,s,true);
        }
        writeGate(batchId,audit);
        if(b.revision()!=input.expectedRevision())ConceptContract.conflict("Source revision changed.");
        if(jdbc.sql("select count(*) from concept_feedback_revision_packet where batch_id=:batch").param("batch",batchId).query(Long.class).single()>=100)
            ConceptContract.conflict("Feedback packet limit reached.");
        var s=new Stored(input.requestId(),b.revision(),selected,null,actor);
        Packet p=rebuild(batchId,b,s,false);
        jdbc.sql("insert into concept_feedback_revision_packet(batch_id,id,source_revision,feedback_ids,packet_sha256,actor,audit_id) values(:batch,:id,:rev,cast(:ids as jsonb),:hash,:actor,:audit)")
            .param("batch",batchId).param("id",s.id()).param("rev",s.revision()).param("ids",json.valueToTree(selected).toString())
            .param("hash",p.sha256()).param("actor",actor).param("audit",audit).update();
        return p;
    }
    /** Called only by the Director controller after exact private four-artifact verification. */
    @Transactional
    public Packet link(UUID batchId,UUID packetId,String expectedHash,UUID targetRun,UUID audit,
                       ConceptCorrectionHistory.View qa,JsonNode baseline,JsonNode revised){
        String actor=actor();Batch b=batch(batchId,true);
        Packet p=rebuild(batchId,b,owned(batchId,packetId,actor),true);
        writeGate(batchId,audit);
        if(b.revision()!=p.sourceRevision()||!p.sha256().equals(expectedHash)||qa==null||targetRun==null||!targetRun.equals(qa.batchId())
            ||!qa.advisoryOnly()||!"NOT_APPROVED".equals(qa.globalLearningStatus()))
            ConceptContract.conflict("Current packet and advisory QA identity required.");
        try{
            requireDistinctRun(p.sourceAgentRun(),targetRun);
            if(!p.input().path("topic").equals(baseline.path("topic"))||!p.input().path("sourceOrigin").equals(baseline.path("sourceOrigin"))
                ||!baseline.path("concepts").isArray()||!revised.path("concepts").isArray()||revised.path("concepts").size()!=3)
                ConceptContract.conflict("Target run baseline mismatch.");
            List<String> original=new ArrayList<>(),actual=new ArrayList<>();
            p.input().path("sourcePins").forEach(n->original.add(n.path("sha256").asText()));
            baseline.path("concepts").forEach(n->actual.add(ConceptContract.hash(json,n)));
            requireBaseline(original,actual);
            var findings=qa.entries().stream().map(e->new Finding(e.finding().id(),e.finding().fieldPath(),e.finding().severity(),
                e.finding().evidence(),e.finding().correction(),e.reevaluation().status())).toList();
            List<Match> matches=new ArrayList<>();Set<String> used=new HashSet<>();
            for(JsonNode n:p.input().path("feedback")){
                var f=new Feedback(UUID.fromString(n.path("id").asText()),n.path("conceptKey").asText(),n.path("field").asText(),
                    n.path("severity").asText(),n.path("evidence").asText(),n.path("correction").asText());
                int i=f.conceptKey().charAt(0)-'A';
                boolean changed=!baseline.path("concepts").get(i).path(f.field()).equals(revised.path("concepts").get(i).path(f.field()));
                matches.add(match(f,findings,changed,used));
            }
            // Lock current target task rows and recheck the exact result identities/conflicts before recording the link.
            var rows=jdbc.sql("select request_id,operation,result_sha256 from agent_task where batch_id=:batch and created_by=:actor and status='CONTRACT_VALIDATED' order by request_id for update")
                .param("batch",targetRun).param("actor",actor).query((r,i)->new TaskPin(r.getObject("request_id",UUID.class),r.getString("operation"),r.getString("result_sha256"))).list();
            if(rows.size()!=4||qa.artifacts().size()!=4||!qa.artifacts().stream().allMatch(a->rows.contains(new TaskPin(a.requestId(),a.operation().name(),a.sha256())))
                ||jdbc.sql("select exists(select 1 from agent_result_conflict c join agent_task t using(request_id) where t.batch_id=:batch)")
                    .param("batch",targetRun).query(Boolean.class).single())
                ConceptContract.conflict("Target QA evidence changed.");
            if(jdbc.sql("""
                    select exists(select 1 from agent_task t
                      join concept_feedback_revision_packet p on p.batch_id=:source and p.id=:packet
                      where t.batch_id=:target and t.created_at < p.created_at)
                    """).param("source",batchId).param("packet",packetId).param("target",targetRun).query(Boolean.class).single())
                ConceptContract.conflict("Target run predates the sealed feedback packet.");
            var evidence=json.createObjectNode().put("targetAgentRun",targetRun.toString()).put("packetSha256",p.sha256())
                .put("recommendation",qa.recommendation()).put("advisoryOnly",true).put("globalLearningStatus","NOT_APPROVED")
                .put("handoffDeliveryVerified",false);
            evidence.set("artifacts",json.valueToTree(qa.artifacts()));evidence.set("matches",json.valueToTree(matches));
            evidence.put("regressionCount",qa.regressions().size()).put("unresolvedClaimCount",qa.unresolvedClaims().size());
            if(p.linkedEvidence()!=null){
                if(!p.linkedEvidence().equals(evidence))ConceptContract.conflict("Packet already has a different immutable QA link.");
                return p;
            }
            // Unique target run prevents reusing one QA chain for different packets.
            int inserted=jdbc.sql("insert into concept_feedback_revision_link(batch_id,packet_id,target_agent_batch,evidence,actor,audit_id) values(:batch,:id,:target,cast(:evidence as jsonb),:actor,:audit) on conflict do nothing")
                .param("batch",batchId).param("id",packetId).param("target",targetRun).param("evidence",evidence.toString()).param("actor",actor).param("audit",audit).update();
            if(inserted!=1)ConceptContract.conflict("Target agent run already linked.");
            return new Packet(p.packetId(),p.sourceBatch(),p.sourceRevision(),p.sourceAgentRun(),p.sha256(),p.input(),evidence);
        }catch(IllegalArgumentException e){throw new ResponseStatusException(HttpStatus.CONFLICT,"Exact feedback-to-QA correspondence required.");}
    }
}
