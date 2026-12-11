package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Durable server-originated admission assertion, not an independent native attestation. */
final class ScenePlanAdmissionReceiptStore {
    private ScenePlanAdmissionReceiptStore() {}
    static String action(UUID packageId,String shot,String operation){
        String path="/api/v1/episode-packages/"+packageId+"/shots/"+shot+"/scene-plan/"+operation;
        String a=("POST_"+path.replaceAll("[^A-Za-z0-9]+","_")).toUpperCase(Locale.ROOT);
        if(a.length()>100)throw new IllegalArgumentException("AUDIT_ACTION_TOO_LONG");
        return a;
    }
    static void requireAudit(JdbcClient jdbc,UUID audit,UUID pkg,String shot,String operation){
        if(audit==null||!Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from production_preflight_audit where id=:audit and passed=true and scope='ALL' and action_key=:action)
                """).param("audit",audit).param("action",action(pkg,shot,operation)).query(Boolean.class).single()))
            throw new IllegalStateException("EXACT_PASSED_PREFLIGHT_REQUIRED");
    }
    static void requireCurrentAudit(JdbcClient jdbc,UUID audit,UUID pkg,String shot,String operation){
        com.architecturalthinking.mediaos.system.DirectorIdentity.requireDirector();
        if(!(org.springframework.web.context.request.RequestContextHolder.getRequestAttributes() instanceof org.springframework.web.context.request.ServletRequestAttributes attrs))
            throw new IllegalStateException("DIRECTOR_HTTP_CONTEXT_REQUIRED");
        var req=attrs.getRequest();
        String expected="/api/v1/episode-packages/"+pkg+"/shots/"+shot+"/scene-plan/"+operation;
        if(!"POST".equals(req.getMethod())||!(req.getContextPath()+expected).equals(req.getRequestURI())
                ||!(req.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> m)||!Objects.equals(audit,m.get("auditId")))
            throw new IllegalStateException("DIRECTOR_REQUEST_AUDIT_MISMATCH");
        requireAudit(jdbc,audit,pkg,shot,operation);
    }
    static void record(JdbcClient jdbc,UUID render,UUID pkg,String shot,UUID request,UUID audit,
                       String issuer,String subject,String json){
        requireAudit(jdbc,audit,pkg,shot,"render");
        if(jdbc.sql("""
                insert into episode_scene_plan_admission_receipt(render_id,package_id,shot_key,request_id,audit_id,director_issuer,director_subject,props_json,props_sha256)
                values(:render,:package,:shot,:request,:audit,:issuer,:subject,:props,:sha)
                """).param("render",render).param("package",pkg).param("shot",shot).param("request",request).param("audit",audit)
                .param("issuer",issuer).param("subject",subject).param("props",json).param("sha",ScenePlanExecutionContract.digest(json.getBytes(StandardCharsets.UTF_8))).update()!=1)
            throw new IllegalStateException("ADMISSION_RECEIPT_NOT_RECORDED");
    }
    record Stored(String raw,String sha,String current,UUID request,UUID audit) {}
    static JsonNode requireRecorded(JdbcClient jdbc,ObjectMapper mapper,UUID pkg,String shot,UUID render){
        Stored s=jdbc.sql("""
                select a.props_json,a.props_sha256,r.input_props::text,a.request_id,a.audit_id
                  from episode_scene_plan_admission_receipt a join remotion_render r on r.id=a.render_id
                  join episode_package_import p on p.id=a.package_id
                 where a.render_id=:render and a.package_id=:package and a.shot_key=:shot
                   and a.director_issuer=p.director_issuer and a.director_subject=p.director_subject
                   and r.project_id='11111111-1111-1111-1111-111111111111'::uuid
                   and r.composition_id='AT-FACTORY-SCENE-PLAN' and r.input_props->>'packageId'=p.id::text
                   and r.input_props->>'shotKey'=a.shot_key and r.input_props->>'sourceSha256'=p.source_sha256
                   and r.input_props->>'episodeKey'=p.episode_key
                """).param("render",render).param("package",pkg).param("shot",shot)
                .query((rs,n)->new Stored(rs.getString(1),rs.getString(2),rs.getString(3),rs.getObject(4,UUID.class),rs.getObject(5,UUID.class)))
                .optional().orElseThrow(()->new IllegalStateException("ADMISSION_RECEIPT_MISSING"));
        requireAudit(jdbc,s.audit(),pkg,shot,"render");
        try{
            if(!ScenePlanExecutionContract.digest(s.raw().getBytes(StandardCharsets.UTF_8)).equals(s.sha()))throw new IllegalArgumentException();
            var reader=mapper.reader().with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .with(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
            JsonNode p=reader.readTree(s.raw()),current=reader.readTree(s.current());
            if(!p.equals(current)||!s.request().toString().equals(p.path("renderRequestId").textValue())
                    ||!s.audit().toString().equals(p.path("auditId").textValue())
                    ||!p.path("directorCpuApproved").isBoolean()||!p.path("directorCpuApproved").booleanValue()
                    ||!p.path("prototypeBytesVerified").isBoolean()||!p.path("prototypeBytesVerified").booleanValue()
                    ||!p.path("previewOnly").isBoolean()||p.path("previewOnly").booleanValue())throw new IllegalArgumentException();
            return p;
        }catch(Exception invalid){throw new IllegalStateException("ADMISSION_RECEIPT_DRIFT",invalid);}
    }
}
