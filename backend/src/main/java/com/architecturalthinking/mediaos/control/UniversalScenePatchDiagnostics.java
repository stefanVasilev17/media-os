package com.architecturalthinking.mediaos.control;

import org.springframework.jdbc.core.simple.JdbcClient;
import java.util.UUID;
import java.util.function.Predicate;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

/**
 * Owner-scoped, read-only replay of a completed generation rejected by the core graph schema.
 * This is diagnostics only: never stages, publishes, repairs, reuses authorization or calls a provider.
 */
public final class UniversalScenePatchDiagnostics {
    private UniversalScenePatchDiagnostics(){}
    public static final String ORIGINAL_SUMMARY="Universal scene PATCH_VALIDATION rejected [GRAPH_SCHEMA]; no source fallback or automatic retry.";
    private static final String SCHEMA_REJECTION="^Universal scene PATCH_VALIDATION rejected \\[GRAPH_SCHEMA(/[A-Z0-9_]+)?\\]; no source fallback or automatic retry\\.$";
    private static final String JSON_REJECTION="Universal scene PATCH_VALIDATION rejected [GRAPH_JSON]; no source fallback or automatic retry.";
    private static final String COMPILER_REJECTION="^AI result not confirmed: JSON_VALIDATION \\[[A-Z_]+\\]\\. Charge settled; response evidence retained; no new draft published\\.$";
    public static boolean isSchemaRejection(String summary){return summary!=null&&(summary.matches(SCHEMA_REJECTION)||JSON_REJECTION.equals(summary)||summary.matches(COMPILER_REJECTION));}
    record Stored(UUID selected,UUID stream,String graph,String graphSha,String patch,String patchSha){}
    public static String diagnose(JdbcClient jdbc,UUID run,String actor){
        if(run==null||actor==null||actor.isBlank())return "EVIDENCE_UNAVAILABLE";
        try{
            var raw=jdbc.sql("""
                select p.selected_version,p.stream_id,v.graph_json,p.graph_sha256,p.patch,p.patch_sha
                from universal_scene_saved_patch p
                join universal_scene_version v on v.stream_id=p.stream_id and v.id=p.selected_version
                join universal_scene_provider_evidence e on e.run_id=p.run_id and e.response_sha=p.patch_sha and e.replayable
                join ai_engineering_step step on step.run_id=e.run_id and step.seq=e.seq and step.call_id=e.call_id and step.state='UNCERTAIN'
                where p.run_id=:run and p.actor_id=:actor
                """).param("run",run).param("actor",actor)
                .query((row,i)->new Stored(row.getObject(1,UUID.class),row.getObject(2,UUID.class),
                    row.getString(3),row.getString(4),row.getString(5),row.getString(6))).optional();
            if(raw.isPresent())return replay(raw.get(),UniversalSceneAssetCatalog::approved,false,true);
            var stored=jdbc.sql("""
                select g.selected_version,g.stream_id,v.graph_json,v.graph_sha256,p.result_json,p.result_sha
                from ai_engineering_run r
                join universal_scene_edit_grant g on g.run_id=r.id
                join director_scene_revision d on d.id=g.source_revision_id and d.run_id=r.id and d.actor_id=r.actor_id
                join universal_scene_stream s on s.id=g.stream_id and s.actor_id=r.actor_id
                join universal_scene_version v on v.stream_id=g.stream_id and v.id=g.selected_version
                join ai_engineering_step p on p.run_id=r.id and p.seq=1 and p.role='universal_scene_edit' and p.state='COMPLETE'
                where r.id=:run and r.actor_id=:actor and r.state='BLOCKED' and (r.summary ~ :summary
                  or (r.id=:jsonRun and r.summary=:jsonSummary and p.result_sha=:jsonSha
                    and exists(select 1 from universal_scene_saved_patch q where q.run_id=r.id and q.actor_id=r.actor_id)))
                  and r.used_calls=1 and r.production_target is null and not r.publication_started
                  and r.candidate_sha is null and r.reviewed_sha is null
                  and r.base_commit=d.base_commit and v.root_commit=d.root_commit and v.input_snapshot=d.input_snapshot
                  and s.shot_id is not distinct from d.shot_id
                  and s.native_episode_id is not distinct from d.native_episode_id
                  and s.native_shot_key is not distinct from d.native_shot_key
                """).param("run",run).param("actor",actor).param("summary",SCHEMA_REJECTION)
                .param("jsonRun",UniversalSceneVersionStore.PRO_JSON_RUN).param("jsonSummary",JSON_REJECTION)
                .param("jsonSha",UniversalSceneVersionStore.PRO_JSON_SHA)
                .query((row,i)->new Stored(row.getObject(1,UUID.class),row.getObject(2,UUID.class),
                    row.getString(3),row.getString(4),row.getString(5),row.getString(6))).optional();
            return stored.map(v->replay(v,UniversalSceneAssetCatalog::approved,UniversalSceneVersionStore.PRO_JSON_RUN.equals(run))).orElse("EVIDENCE_UNAVAILABLE");
        }catch(RuntimeException unavailable){
            // Preserve history availability; never reveal SQL, model text or arbitrary exception messages.
            return "EVIDENCE_UNAVAILABLE";
        }
    }
    static String replay(Stored v,Predicate<Asset> assets){return replay(v,assets,false);}
    private static String replay(Stored v,Predicate<Asset> assets,boolean exactJson){return replay(v,assets,exactJson,false);}
    private static String replay(Stored v,Predicate<Asset> assets,boolean exactJson,boolean rawEvidence){
        if(v==null||v.selected()==null||v.stream()==null||v.graph()==null||v.patch()==null||
                !UniversalSceneGraphJson.digest(v.graph()).equals(v.graphSha())||
                !UniversalSceneGraphJson.digest(v.patch()).equals(v.patchSha()))
            return "EVIDENCE_DIGEST_MISMATCH";
        final Scene current;
        try{
            current=UniversalSceneGraphJson.read(v.graph(),assets);
            if(!current.version().equals(v.selected())||!current.shot().equals(v.stream()))
                return "EVIDENCE_IDENTITY_MISMATCH";
        }catch(IllegalArgumentException ex){return "BASE_GRAPH_UNAVAILABLE";}
        try{
            // The UUID is in-memory only, never persisted or authorized.
            String patch=v.patch();
            if(rawEvidence)patch=UniversalSceneResponseCompiler.compile(patch);
            else if(exactJson){
                if(!UniversalSceneVersionStore.PRO_JSON_SHA.equals(v.patchSha()))return "EVIDENCE_DIGEST_MISMATCH";
                patch=UniversalSceneGraphJson.recoverEncodedStructures(patch).json();
            }
            UniversalSceneGraphJson.apply(current,v.selected(),UUID.randomUUID(),patch,assets);
            return "CORE_SCHEMA_VALID_NOW";
        }catch(UniversalSceneResponseCompiler.Rejected invalid){
            return "COMPILER_"+invalid.code();
        }catch(SchemaViolation invalid){
            // Only the authenticated owner receives bounded property identifiers, never their values.
            // Core admission remains unchanged, and runtime logs still use only the fixed rule code.
            String code="GRAPH_SCHEMA/"+invalid.rule();
            if("PROPERTY_NOT_ALLOWED".equals(invalid.rule())&&!invalid.unsupportedProperties().isEmpty())
                return code+"; unsupported properties ("+invalid.unsupportedProperties().size()+"): "+
                    String.join(", ",invalid.unsupportedProperties());
            return code;
        }catch(IllegalArgumentException invalid){
            return "OTHER_VALIDATION_REJECTED";
        }
    }
}
