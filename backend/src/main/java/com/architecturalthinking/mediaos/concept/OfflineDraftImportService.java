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
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** One immutable review-only draft per sealed packet. No agent or episode writes. */
@Service
public class OfflineDraftImportService {
    private final JdbcClient jdbc;
    private final ObjectMapper json;
    private final FeedbackRevisionService packets;
    private final ConceptStudioService studio;
    private final FeedbackAwareJson contract=new FeedbackAwareJson();
    private final boolean enabled;
    public OfflineDraftImportService(JdbcClient jdbc,ObjectMapper json,FeedbackRevisionService packets,ConceptStudioService studio,Environment env){
        this.jdbc=jdbc;this.json=json;this.packets=packets;this.studio=studio;
        enabled=env.getProperty("mediaos.concept-studio.enabled",Boolean.class,false)
            &&env.getProperty("mediaos.concept-director-feedback.enabled",Boolean.class,false)
            &&env.getProperty("mediaos.concept-feedback-revision.enabled",Boolean.class,false)
            &&env.getProperty("mediaos.concept-feedback-aware-v2.enabled",Boolean.class,false)
            &&env.getProperty("mediaos.concept-offline-draft-import.enabled",Boolean.class,false);
    }
    public record Command(UUID requestId,UUID targetRun,UUID revisionRequest,UUID qaRequest,
        String expectedPacketSha256,String expectedInputSha256,String expectedRevisionSha256,String expectedQaSha256,
        String revisionJson,String qaJson,boolean confirmImport){}
    public record Receipt(UUID draftBatchId,String provenance,boolean advisoryOnly,boolean deliveryVerified,boolean reviewerIdentityVerified,boolean approvalAuthorized){}
    private record Existing(UUID draft,UUID source,UUID packet,String actor,JsonNode identity){}
    @Transactional
    public Receipt importDraft(UUID source,UUID packetId,Command c,UUID audit){
        String actor=DirectorIdentity.requireDirector().auditName();
        if(!enabled)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Offline draft import disabled.");
        if(c==null||!c.confirmImport()||c.requestId()==null||c.targetRun()==null||c.revisionRequest()==null||c.qaRequest()==null)
            ConceptContract.bad("Exact offline identities and explicit Director confirmation required.");
        int current=jdbc.sql("select revision from concept_batch where id=:id and project_id=:project for update")
            .param("id",source).param("project",ProductionOverviewService.PROJECT_ID).query(Integer.class).optional()
            .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Source concept batch not found."));
        if(audit==null||!jdbc.sql("select exists(select 1 from production_preflight_audit where id=:id and passed=true and episode_id=:ep)")
            .param("id",audit).param("ep",ProductionOverviewService.EPISODE_ID).query(Boolean.class).single())
            ConceptContract.conflict("Audited Director preflight required.");
        var p=packets.read(source,packetId);
        try{
            String revisionRaw=OfflineDraftIdentity.rawHash(c.revisionJson()),qaRaw=OfflineDraftIdentity.rawHash(c.qaJson());
            var h=contract.input(p,c.targetRun(),c.revisionRequest(),c.qaRequest());
            var validated=contract.acceptedDraft(h,c.revisionJson(),c.qaJson());
            var v=validated.validation();
            if(!OfflineDraftIdentity.matchesExpected(c.expectedPacketSha256(),p.sha256())
                ||!OfflineDraftIdentity.matchesExpected(c.expectedInputSha256(),h.binding().inputSha256())
                ||!OfflineDraftIdentity.matchesExpected(c.expectedRevisionSha256(),v.revisionSha256())
                ||!OfflineDraftIdentity.matchesExpected(c.expectedQaSha256(),v.qaSha256()))
                ConceptContract.conflict("Preview identity changed. Validate the exact documents again.");
            var identity=new OfflineDraftIdentity(c.requestId(),c.targetRun(),c.revisionRequest(),c.qaRequest(),
                p.sha256(),h.binding().inputSha256(),v.revisionSha256(),v.qaSha256(),revisionRaw,qaRaw);
            JsonNode identityNode=json.valueToTree(identity);
            var prior=jdbc.sql("select draft_batch_id,source_batch_id,packet_id,director_actor,identity_json::text from concept_offline_draft_import where request_id=:request")
                .param("request",c.requestId()).query((r,i)->new Existing(r.getObject(1,UUID.class),r.getObject(2,UUID.class),r.getObject(3,UUID.class),r.getString(4),parse(r.getString(5)))).optional();
            if(prior.isPresent()){
                var old=prior.get();
                if(!source.equals(old.source())||!packetId.equals(old.packet())||!actor.equals(old.actor())||!identityNode.equals(old.identity()))
                    ConceptContract.conflict("Offline import request identity conflict.");
                return receipt(old.draft());
            }
            if(current!=p.sourceRevision()||jdbc.sql("select exists(select 1 from concept_approval where batch_id=:id)")
                .param("id",source).query(Boolean.class).single())
                ConceptContract.conflict("Source is stale or already approved.");
            if(v.verdict().changedFieldCount()==0)ConceptContract.conflict("No actual revision to save.");
            if(jdbc.sql("select exists(select 1 from concept_offline_draft_import where source_batch_id=:source and packet_id=:packet)")
                .param("source",source).param("packet",packetId).query(Boolean.class).single())
                ConceptContract.conflict("This packet already has an immutable offline draft.");
            var evidence=json.createObjectNode().put("provenance","OFFLINE_UNATTESTED_V2").put("advisoryOnly",true)
                .put("deliveryVerified",false).put("reviewerIdentityVerified",false).put("approvalAuthorized",false)
                .put("globalLearningStatus","NOT_APPROVED");
            evidence.set("sourcePins",p.input().path("sourcePins"));evidence.set("revisionMetadata",validated.revisionMetadata());
            evidence.set("qaDocument",validated.qaDocument());evidence.set("verdict",json.valueToTree(v.verdict()));
            if(evidence.toString().getBytes(StandardCharsets.UTF_8).length>400000)ConceptContract.bad("Offline evidence exceeds storage limit.");
            var saved=studio.create(new ConceptContract.BatchInput(p.input().path("topic").asText(),
                p.input().path("sourceOrigin").asText(),validated.concepts()),audit);
            UUID draft=(UUID)saved.get("id");
            int inserted=jdbc.sql("""
                insert into concept_offline_draft_import(draft_batch_id,source_batch_id,packet_id,source_revision,request_id,
                    target_run,revision_request,qa_request,identity_json,evidence,director_actor,preflight_audit_id)
                values(:draft,:source,:packet,:rev,:request,:target,:revisionRequest,:qaRequest,cast(:identity as jsonb),cast(:evidence as jsonb),:actor,:audit)
                on conflict do nothing
                """).param("draft",draft).param("source",source).param("packet",packetId).param("rev",p.sourceRevision())
                .param("request",c.requestId()).param("target",c.targetRun()).param("revisionRequest",c.revisionRequest()).param("qaRequest",c.qaRequest())
                .param("identity",identityNode.toString()).param("evidence",evidence.toString()).param("actor",actor).param("audit",audit).update();
            if(inserted!=1)ConceptContract.conflict("Offline import identity already exists. No duplicate draft saved.");
            return receipt(draft);
        }catch(IOException|IllegalArgumentException e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Offline revision or QA contract invalid.");}
    }
    private Receipt receipt(UUID draft){return new Receipt(draft,"OFFLINE_UNATTESTED_V2",true,false,false,false);}
    private JsonNode parse(String raw){try{return json.readTree(raw);}catch(IOException e){throw new IllegalStateException("Invalid stored offline identity.",e);}}
}
