package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import static com.architecturalthinking.mediaos.workflow.ScenePlanVisualRevision.Draft;

/** Append-only database candidate; requires the separately proposed schema contract.
 * All access must occur inside the owner-scoped package transaction. No migration or auto-DDL. */
final class ScenePlanVisualRevisionLedger {
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    ScenePlanVisualRevisionLedger(JdbcClient jdbc,ObjectMapper mapper){
        this.jdbc=Objects.requireNonNull(jdbc);this.mapper=Objects.requireNonNull(mapper);
    }
    private static final String COLUMNS="request_id,package_id,shot_key,visual_revision,parent_request_id,revision_sha256,payload_json";
    Draft latest(UUID packageId,String shot){
        List<Draft> revisions=history(packageId,shot);
        return revisions.isEmpty()?null:revisions.get(revisions.size()-1);
    }
    List<Draft> history(UUID packageId,String shot){
        List<Draft> rows=jdbc.sql("select "+COLUMNS+" from episode_package_scene_revision where package_id=:package and shot_key=:shot order by visual_revision limit 101")
                .param("package",packageId).param("shot",shot).query(this::read).list();
        if(rows.size()>100)throw new IllegalStateException("REVISION_HISTORY_LIMIT_EXCEEDED");
        Draft previous=null;
        for(Draft d:rows){
            if(d.ordinal()!=(previous==null?1:previous.ordinal()+1)
                    ||!Objects.equals(d.parentRequestId(),previous==null?null:previous.request().requestId())
                    ||!Objects.equals(d.parentRevisionSha256(),previous==null?null:previous.revisionSha256()))
                throw new IllegalStateException("REVISION_HISTORY_CHAIN_INVALID");
            previous=d;
        }
        return List.copyOf(rows);
    }
    Draft find(UUID packageId,UUID requestId){
        return jdbc.sql("select "+COLUMNS+" from episode_package_scene_revision where package_id=:package and request_id=:request")
                .param("package",packageId).param("request",requestId).query(this::read).optional().orElse(null);
    }
    void append(Draft draft,String issuer,String subject,UUID auditId){
        if(auditId==null||issuer==null||issuer.isBlank()||subject==null||subject.isBlank()
                ||!draft.revisionSha256().equals(ScenePlanVisualRevision.digest(draft)))
            throw new IllegalArgumentException("INVALID_REVISION_LEDGER_ENTRY");
        Draft prior=latest(draft.packageId(),draft.shotKey());
        if(draft.ordinal()!=(prior==null?1:prior.ordinal()+1)
                ||!Objects.equals(draft.parentRequestId(),prior==null?null:prior.request().requestId())
                ||!Objects.equals(draft.parentRevisionSha256(),prior==null?null:prior.revisionSha256()))
            throw new IllegalStateException("REVISION_PARENT_CHANGED");
        String payload;
        try{payload=mapper.writeValueAsString(draft);}catch(JsonProcessingException ex){throw new IllegalStateException("REVISION_SERIALIZATION_FAILED",ex);}
        int inserted=jdbc.sql("""
                insert into episode_package_scene_revision(request_id,package_id,shot_key,visual_revision,
                    parent_request_id,revision_sha256,payload_json,director_issuer,director_subject,preflight_audit_id)
                values(:request,:package,:shot,:ordinal,:parent,:sha,:payload,:issuer,:subject,:audit)
                on conflict do nothing
                """).param("request",draft.request().requestId()).param("package",draft.packageId())
                .param("shot",draft.shotKey()).param("ordinal",draft.ordinal())
                .param("parent",draft.parentRequestId(),java.sql.Types.OTHER).param("sha",draft.revisionSha256())
                .param("payload",payload).param("issuer",issuer).param("subject",subject).param("audit",auditId).update();
        if(inserted!=1)throw new IllegalStateException("REVISION_REQUEST_OR_ORDINAL_CONFLICT");
        if(!draft.equals(find(draft.packageId(),draft.request().requestId())))throw new IllegalStateException("REVISION_READBACK_MISMATCH");
    }
    private Draft read(ResultSet rs,int row) throws SQLException{
        try {
            Draft d=mapper.readValue(rs.getString("payload_json"),Draft.class);
            if(!rs.getObject("request_id",UUID.class).equals(d.request().requestId())
                    ||!rs.getObject("package_id",UUID.class).equals(d.packageId())||!rs.getString("shot_key").equals(d.shotKey())
                    ||rs.getInt("visual_revision")!=d.ordinal()||!Objects.equals(rs.getObject("parent_request_id",UUID.class),d.parentRequestId())
                    ||!rs.getString("revision_sha256").equals(d.revisionSha256())||!d.revisionSha256().equals(ScenePlanVisualRevision.digest(d)))
                throw new IllegalStateException("REVISION_LEDGER_IDENTITY_MISMATCH");
            return d;
        }catch(JsonProcessingException ex){throw new IllegalStateException("REVISION_DESERIALIZATION_FAILED",ex);}
    }
}
