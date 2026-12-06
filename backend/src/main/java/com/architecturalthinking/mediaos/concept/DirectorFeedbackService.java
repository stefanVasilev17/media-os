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
import java.time.OffsetDateTime;
import java.util.*;
import static com.architecturalthinking.mediaos.concept.DirectorFeedbackContract.*;

@Service
public class DirectorFeedbackService {
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final boolean enabled;
    public DirectorFeedbackService(JdbcClient jdbc, ObjectMapper mapper, Environment env) {
        this.jdbc=jdbc; this.mapper=mapper;
        enabled=env.getProperty("mediaos.concept-studio.enabled",Boolean.class,false)
                && env.getProperty("mediaos.concept-director-feedback.enabled",Boolean.class,false);
    }
    public record Feedback(UUID id,UUID conceptRevisionId,int revision,String conceptKey,String hash,String field,
                           String severity,String evidence,String correction,String actor,UUID auditId,String createdAt) {}
    public record Review(UUID id,UUID feedbackId,UUID conceptRevisionId,int revision,String hash,String outcome,
                         boolean fieldChanged,String evidence,String actor,UUID auditId,String createdAt) {}
    public record History(List<Feedback> feedback,List<Review> reviews,boolean writable) {}
    private record Revision(UUID id,int number,String key,String hash,JsonNode payload) {}

    private String actor() {
        String actor=DirectorIdentity.requireDirector().auditName();
        if(!enabled)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Director feedback is disabled.");
        return actor;
    }
    private int batch(UUID id,boolean lock) {
        return jdbc.sql("select revision from concept_batch where id=:id and project_id=:project"+(lock?" for update":""))
                .param("id",id).param("project",ProductionOverviewService.PROJECT_ID).query(Integer.class).optional()
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Concept batch not found."));
    }
    private boolean approved(UUID id) {
        return jdbc.sql("select exists(select 1 from concept_approval where batch_id=:id)")
                .param("id",id).query(Boolean.class).single();
    }
    private void writeGate(UUID batch,UUID audit) {
        if(audit==null||!jdbc.sql("select exists(select 1 from production_preflight_audit where id=:id and passed=true and episode_id=:episode)")
                .param("id",audit).param("episode",ProductionOverviewService.EPISODE_ID).query(Boolean.class).single())
            ConceptContract.conflict("Audited Director preflight required.");
        if(approved(batch))ConceptContract.conflict("Approved batch is read-only.");
    }
    private Revision revision(UUID batch,UUID id) {
        return jdbc.sql("select id,batch_revision,concept_key,payload_hash,payload::text from concept_revision where batch_id=:batch and id=:id")
                .param("batch",batch).param("id",id).query((r,i)->new Revision(r.getObject("id",UUID.class),
                        r.getInt("batch_revision"),r.getString("concept_key"),r.getString("payload_hash"),parse(r.getString("payload"))))
                .optional().orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,"Concept revision not found."));
    }
    private JsonNode parse(String payload) {
        try{return mapper.readTree(payload);}catch(Exception e){throw new IllegalStateException("Invalid stored concept.",e);}
    }
    private Revision pinned(UUID batch,UUID id,int current,int expected,String hash) {
        Revision r=revision(batch,id);
        if(current!=expected||r.number()!=expected||!r.hash().equals(hash)||!r.hash().equals(ConceptContract.hash(mapper,r.payload())))
            ConceptContract.conflict("Exact current concept revision and hash required.");
        return r;
    }
    private List<Feedback> feedback(UUID batch) {
        return jdbc.sql("select * from concept_director_feedback where batch_id=:batch order by created_at,id")
                .param("batch",batch).query((r,i)->new Feedback(r.getObject("id",UUID.class),r.getObject("concept_revision_id",UUID.class),
                        r.getInt("revision_number"),r.getString("concept_key"),r.getString("concept_hash"),r.getString("field_name"),
                        r.getString("severity"),r.getString("evidence"),r.getString("correction"),r.getString("actor"),
                        r.getObject("audit_id",UUID.class),r.getObject("created_at",OffsetDateTime.class).toString())).list();
    }
    private List<Review> reviews(UUID batch) {
        return jdbc.sql("select * from concept_director_feedback_review where batch_id=:batch order by revision_number,created_at,id")
                .param("batch",batch).query((r,i)->new Review(r.getObject("id",UUID.class),r.getObject("feedback_id",UUID.class),
                        r.getObject("concept_revision_id",UUID.class),r.getInt("revision_number"),r.getString("concept_hash"),
                        r.getString("outcome"),r.getBoolean("field_changed"),r.getString("evidence"),r.getString("actor"),
                        r.getObject("audit_id",UUID.class),r.getObject("created_at",OffsetDateTime.class).toString())).list();
    }
    @Transactional(readOnly=true,isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public History history(UUID batch) {
        actor();batch(batch,false);
        return new History(feedback(batch),reviews(batch),!approved(batch));
    }
    @Transactional
    public History add(UUID batch,Input raw,UUID audit) {
        String actor=actor();Input input;
        try{input=validate(raw);}catch(IllegalArgumentException e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,e.getMessage());}
        int current=batch(batch,true);
        var all=feedback(batch);
        var existing=all.stream().filter(f->f.id().equals(input.requestId())).findFirst();
        if(existing.isPresent()){
            var f=existing.get();
            if(!f.actor().equals(actor)||!f.conceptRevisionId().equals(input.conceptRevisionId())||f.revision()!=input.expectedRevision()
                    ||!f.hash().equals(input.expectedHash())||!f.field().equals(input.field())||!f.severity().equals(input.severity())
                    ||!f.evidence().equals(input.evidence())||!f.correction().equals(input.correction()))
                ConceptContract.conflict("Feedback request ID already used.");
            return new History(all,reviews(batch),!approved(batch));
        }
        writeGate(batch,audit);
        if(all.size()>=100)ConceptContract.conflict("Feedback limit reached for this batch.");
        var r=pinned(batch,input.conceptRevisionId(),current,input.expectedRevision(),input.expectedHash());
        if(!r.payload().has(input.field()))ConceptContract.conflict("Field not present in concept.");
        ConceptContract.bounded(input.evidence(),10,2000,"evidence");
        ConceptContract.bounded(input.correction(),10,2000,"correction");
        jdbc.sql("""
                insert into concept_director_feedback(batch_id,id,concept_revision_id,revision_number,concept_key,concept_hash,
                    field_name,severity,evidence,correction,actor,audit_id)
                values(:batch,:id,:revision,:number,:key,:hash,:field,:severity,:evidence,:correction,:actor,:audit)
                """).param("batch",batch).param("id",input.requestId()).param("revision",r.id()).param("number",r.number())
                .param("key",r.key()).param("hash",r.hash()).param("field",input.field()).param("severity",input.severity())
                .param("evidence",input.evidence()).param("correction",input.correction()).param("actor",actor).param("audit",audit).update();
        return new History(feedback(batch),reviews(batch),true);
    }
    @Transactional
    public History review(UUID batch,UUID feedbackId,ReviewInput raw,UUID audit) {
        String actor=actor();ReviewInput input;
        try{input=validate(raw);}catch(IllegalArgumentException e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,e.getMessage());}
        if(feedbackId==null)ConceptContract.bad("Feedback ID required.");
        int current=batch(batch,true);
        var all=feedback(batch);
        var f=all.stream().filter(v->v.id().equals(feedbackId)).findFirst()
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Feedback not found."));
        var previous=reviews(batch);
        var existing=previous.stream().filter(v->v.id().equals(input.requestId())).findFirst();
        if(existing.isPresent()){
            var v=existing.get();
            if(!v.actor().equals(actor)||!v.feedbackId().equals(feedbackId)||!v.conceptRevisionId().equals(input.conceptRevisionId())
                    ||v.revision()!=input.expectedRevision()||!v.hash().equals(input.expectedHash())
                    ||!v.outcome().equals(input.outcome())||!v.evidence().equals(input.evidence()))
                ConceptContract.conflict("Feedback review request ID already used.");
            return new History(all,previous,!approved(batch));
        }
        writeGate(batch,audit);
        var original=revision(batch,f.conceptRevisionId());
        var target=pinned(batch,input.conceptRevisionId(),current,input.expectedRevision(),input.expectedHash());
        if(original.number()!=f.revision()||!original.key().equals(f.conceptKey())||!original.hash().equals(f.hash())
                ||!original.hash().equals(ConceptContract.hash(mapper,original.payload())))
            ConceptContract.conflict("Original feedback revision identity changed.");
        boolean changed=!original.payload().path(f.field()).equals(target.payload().path(f.field()));
        try{verifyReview(original.number(),original.key(),target.number(),target.key(),changed,input.outcome());}
        catch(IllegalArgumentException e){throw new ResponseStatusException(HttpStatus.CONFLICT,e.getMessage());}
        if(previous.stream().anyMatch(v->v.feedbackId().equals(feedbackId)&&v.conceptRevisionId().equals(target.id())))
            ConceptContract.conflict("This revision already has an immutable review.");
        ConceptContract.bounded(input.evidence(),10,2000,"review evidence");
        jdbc.sql("""
                insert into concept_director_feedback_review(batch_id,id,feedback_id,concept_revision_id,
                    revision_number,concept_hash,outcome,field_changed,evidence,actor,audit_id)
                values(:batch,:id,:feedback,:revision,:number,:hash,:outcome,:changed,:evidence,:actor,:audit)
                """).param("batch",batch).param("id",input.requestId()).param("feedback",feedbackId).param("revision",target.id())
                .param("number",target.number()).param("hash",target.hash()).param("outcome",input.outcome()).param("changed",changed)
                .param("evidence",input.evidence()).param("actor",actor).param("audit",audit).update();
        return new History(all,reviews(batch),true);
    }
}
