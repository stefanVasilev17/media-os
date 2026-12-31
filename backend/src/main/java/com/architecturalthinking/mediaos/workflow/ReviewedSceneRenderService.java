package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.remotion.StorageHealthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

import static com.architecturalthinking.mediaos.workflow.ProductionOverviewService.PROJECT_ID;

/** Only private REVIEW jobs. Never modifies an original render, lock or voice. */
@Service
public class ReviewedSceneRenderService {
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final EpisodeRevisionVideoController nativeIntake;
    private final StorageHealthService storage;
    private final MediaObjectStore objects;
    private final boolean enabled;
    public ReviewedSceneRenderService(JdbcClient jdbc,ObjectMapper mapper,EpisodeRevisionVideoController nativeIntake,
            StorageHealthService storage,MediaObjectStore objects,@Value("${mediaos.ai.control-autonomous.scene-release-enabled:false}") boolean enabled){
        this.jdbc=jdbc;this.mapper=mapper;this.nativeIntake=nativeIntake;this.storage=storage;this.objects=objects;this.enabled=enabled;
    }
    private static ResponseStatusException denied(String msg){return new ResponseStatusException(HttpStatus.CONFLICT,msg);}
    private record Release(UUID id,UUID revision,UUID shot,UUID episode,String shotKey,String sha,JsonNode snapshot,String runtime,String digest){String workerSha(){return runtime==null?sha:runtime;}}
    private JsonNode json(String text){try{return mapper.readTree(text);}catch(Exception e){throw denied("Invalid approved manifest.");}}
    private String serialize(Object value){try{return mapper.writeValueAsString(value);}catch(Exception e){throw denied("Invalid approved manifest.");}}
    private Release ready(UUID run,String actor){
        return jdbc.sql("""
            select id,revision_id,shot_id,native_episode_id,native_shot_key,commit_sha,snapshot::text,runtime_commit,dynamic_candidate_sha
            from director_scene_ready_release where run_id=:run and actor_id=:actor order by created_at desc limit 1
            """).param("run",run).param("actor",actor).query((r,n)->new Release(r.getObject(1,UUID.class),r.getObject(2,UUID.class),
                r.getObject(3,UUID.class),r.getObject(4,UUID.class),r.getString(5),r.getString(6),json(r.getString(7)),r.getString(8),r.getString(9)))
            .optional().orElseThrow(()->denied("Selected revision has no fresh, exact reviewed Worker release."));
    }
    public Map<String,Object> status(UUID run){return readStatus(run,DirectorIdentity.requireDirector().auditName());}
    /** Internal background-task reader: both task and inspected run must belong to the same active durable grant owner. */
    public Map<String,Object> statusForOwner(UUID run,String actor,UUID grant){
        if(run==null||actor==null||actor.isBlank()||grant==null||!jdbc.sql("""
            select exists(select 1 from ai_engineering_run a join ai_engineering_run target on target.actor_id=a.actor_id
              where a.id=:grant and a.actor_id=:actor and a.state='RUNNING' and not a.cancel_requested and a.expires_at>now() and target.id=:run)
            """).param("grant",grant).param("actor",actor).param("run",run).query(Boolean.class).single())
            throw denied("Exact active render owner grant required.");
        return readStatus(run,actor);
    }
    private Map<String,Object> readStatus(UUID run,String actor){
        var graph=jdbc.sql("""
            select r.id,r.status,r.progress,v.root_commit,r.video_object_key,r.video_sha256,l.render_id is not null,r.composition_id,r.input_props->>'shotKey',r.updated_at,
                   fp.stream_id is not null,r.input_props->>'packageId',v.id,v.source_revision_id
            from universal_scene_render_receipt q join universal_scene_version v on v.stream_id=q.stream_id and v.id=q.version_id
            left join universal_scene_package_origin o on o.stream_id=q.stream_id
            left join universal_scene_package_first_pass_origin fp on fp.stream_id=q.stream_id
            join remotion_render r on r.id=q.render_id and r.input_props=q.manifest
            left join director_scene_review_lock l on l.render_id=r.id and l.actor_id=q.actor_id
            where v.run_id=:run and q.actor_id=:actor and (o.stream_id is not null or fp.stream_id is not null) order by q.created_at desc limit 1
            """).param("run",run).param("actor",actor).query((r,n)->{
                Map<String,Object> out=new LinkedHashMap<>();
                out.put("renderId",r.getObject(1));out.put("state",r.getString(2));out.put("progress",r.getInt(3));out.put("commitSha",r.getString(4));
                out.put("reviewLocked",r.getBoolean(7));out.put("compositionId",r.getString(8));out.put("shotKey",r.getString(9));
                out.put("updatedAt",r.getTimestamp(10).toInstant().toString());
                if(r.getBoolean(11)){
                    out.put("firstPass",true);out.put("packageId",r.getString(12));out.put("versionId",r.getString(13));
                    out.put("sourceRevisionId",r.getString(14));
                }
                if("SUCCEEDED".equals(r.getString(2))&&r.getString(5)!=null){
                    out.put("videoUrl","/api/v1/remotion/renders/"+r.getObject(1)+"/video");
                    if(r.getString(6)!=null&&r.getString(6).matches("[a-f0-9]{64}"))out.put("artifactSha256",r.getString(6));
                }
                return out;
            }).optional();
        if(graph.isPresent())return graph.get();
        var firstPass=jdbc.sql("""
            select h.package_id,h.shot_key,h.source_revision_id,h.version_id,h.root_commit,h.frames,
               exists(select 1 from episode_factory_worker_capability cap where cap.source_commit=h.root_commit
                 and cap.build_checked and cap.universal_scene_build_checked and cap.reviewed_release_protocol
                 and cap.reviewed_baseline and cap.last_heartbeat_at>now()-interval '120 seconds')
            from universal_scene_first_pass_reviewed_head h where h.run_id=:run and h.actor_id=:actor
            """).param("run",run).param("actor",actor)
            .query((r,n)->Map.<String,Object>of("state","NOT_QUEUED","firstPass",true,"packageId",r.getString(1),"shotKey",r.getString(2),
                "sourceRevisionId",r.getString(3),"versionId",r.getString(4),"commitSha",r.getString(5),"maximumFrames",r.getInt(6),
                "ready",enabled&&r.getBoolean(7)&&r.getInt(6)<=9054&&objects.writable())).optional();
        if(firstPass.isPresent())return firstPass.get();
        return jdbc.sql("""
            select r.id,r.status,r.progress,e.commit_sha,r.video_object_key,r.video_sha256,l.render_id is not null,r.composition_id,r.input_props->>'shotKey',r.updated_at
            from director_scene_render q join director_scene_release e on e.id=q.release_id join remotion_render r on r.id=q.render_id
            left join director_scene_review_lock l on l.render_id=r.id and l.actor_id=q.actor_id
            where e.run_id=:run and q.actor_id=:actor and e.commit_sha=(select commit_sha from ai_engineering_run where id=:run) order by q.created_at desc limit 1
            """).param("run",run).param("actor",actor).query((r,n)->{
                Map<String,Object> out=new LinkedHashMap<>();
                out.put("renderId",r.getObject(1));out.put("state",r.getString(2));out.put("progress",r.getInt(3));out.put("commitSha",r.getString(4));
                out.put("reviewLocked",r.getBoolean(7));
                out.put("compositionId",r.getString(8));out.put("shotKey",r.getString(9));
                out.put("updatedAt",r.getTimestamp(10).toInstant().toString());
                if("SUCCEEDED".equals(r.getString(2))&&r.getString(5)!=null){
                    out.put("videoUrl","/api/v1/remotion/renders/"+r.getObject(1)+"/video");
                    if(r.getString(6)!=null&&r.getString(6).matches("[a-f0-9]{64}"))out.put("artifactSha256",r.getString(6));
                }
                return out;
            }).optional().orElse(Map.of("state","NOT_QUEUED"));
    }
    private record ReviewArtifact(String key,String sha,long bytes,String receiptKind){}
    private ReviewArtifact lockArtifact(UUID run,UUID revision,UUID render,String commit,String hash,String actor){
        var graph=jdbc.sql("""
            select r.video_object_key,r.video_sha256,r.video_object_bytes
            from universal_scene_render_receipt q join universal_scene_version v on v.stream_id=q.stream_id and v.id=q.version_id
            left join universal_scene_package_origin o on o.stream_id=q.stream_id
            left join universal_scene_package_first_pass_origin fp on fp.stream_id=q.stream_id
            join remotion_render r on r.id=q.render_id and r.input_props=q.manifest
            where r.id=:render and v.source_revision_id=:revision and v.run_id=:run and v.root_commit=:commit
              and q.actor_id=:actor and q.actor_issuer=:issuer and q.actor_subject=:subject
              and r.project_id=:project and r.status='SUCCEEDED' and r.profile='REVIEW' and r.media_type='video/mp4'
              and r.video_object_key is not null and r.video_sha256=:hash and r.video_object_bytes>0
              and ((o.stream_id is not null and r.composition_id='EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL'
                   and universal_scene_package_render_admitted(r.id,r.input_props,true))
                or (fp.stream_id is not null and universal_scene_first_pass_render_admitted(r.id,r.input_props,true)))
            """).param("run",run).param("revision",revision).param("render",render).param("commit",commit).param("hash",hash)
            .param("actor",actor).param("issuer",DirectorIdentity.requireDirector().issuer()).param("subject",DirectorIdentity.requireDirector().subject())
            .param("project",PROJECT_ID).query((r,n)->new ReviewArtifact(r.getString(1),r.getString(2),r.getLong(3),"UNIVERSAL")).optional();
        if(graph.isPresent())return graph.get();
        return jdbc.sql("""
            select r.video_object_key,r.video_sha256,r.video_object_bytes
            from director_scene_render q join director_scene_release e on e.id=q.release_id
            join director_scene_release_input i on i.revision_id=e.revision_id and i.run_id=e.run_id and i.actor_id=e.actor_id
            join ai_engineering_run a on a.id=e.run_id and a.commit_sha=e.commit_sha and a.actor_id=e.actor_id
            join remotion_render r on r.id=q.render_id
            join episode_package_shot sh on sh.id=i.shot_id join episode_package_import p on p.id=sh.package_id
            where q.render_id=:render and q.revision_id=:revision and q.actor_id=:actor and e.actor_id=:actor
              and e.revision_id=:revision and e.run_id=:run and e.commit_sha=:commit and e.state='HEALTHY'
              and a.state='READY' and a.phase='DRAFT_PR' and a.candidate_sha=a.reviewed_sha and not a.cancel_requested
              and e.runtime_commit is not null and p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid and p.episode_key='EP0072' and sh.shot_key='SHOT04'
              and p.director_issuer=:issuer and p.director_subject=:subject
              and r.project_id=:project and r.status='SUCCEEDED' and r.profile='REVIEW' and r.media_type='video/mp4'
              and r.composition_id='EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL' and r.input_props=q.manifest
              and q.manifest->>'sourceRevisionId'=q.revision_id::text and q.manifest->>'reviewedReleaseId'=e.id::text
              and q.manifest->>'expectedSourceCommit'=e.runtime_commit and q.manifest->>'dynamicSceneCommit'=e.commit_sha
              and q.manifest->>'dynamicCandidateSha256'=e.dynamic_candidate_sha
              and q.manifest->>'voiceTakeId'=i.snapshot->>'take' and q.manifest->>'audioSha256'=i.snapshot->>'audio'
              and r.video_object_key is not null and r.video_sha256=:hash and r.video_object_bytes>0
            """).param("run",run).param("revision",revision).param("render",render).param("commit",commit).param("hash",hash)
            .param("actor",actor).param("issuer",DirectorIdentity.requireDirector().issuer()).param("subject",DirectorIdentity.requireDirector().subject())
            .param("project",PROJECT_ID).query((r,n)->new ReviewArtifact(r.getString(1),r.getString(2),r.getLong(3),"LEGACY"))
            .optional().orElseThrow(()->denied("Exact current reviewed SHOT04 MP4 required."));
    }
    /** Append-only visual revision LOCK; the pre-existing canonical shot LOCK is never replaced. */
    @Transactional
    public Map<String,Object> lock(UUID run,UUID revision,UUID render,String commit,String hash,boolean confirmed,UUID audit){
        String actor=DirectorIdentity.requireDirector().auditName();
        if(!enabled||!confirmed||revision==null||render==null||commit==null||!commit.matches("[a-f0-9]{40}")||hash==null||!hash.matches("[a-f0-9]{64}")||audit==null||!objects.readable()
                ||!jdbc.sql("select exists(select 1 from ai_control_engineering_audit where id=:audit and actor_id=:actor)").param("audit",audit).param("actor",actor).query(Boolean.class).single())throw denied("Audited exact visual revision LOCK required.");
        jdbc.sql("select pg_advisory_xact_lock(172031)").query((r,n)->true).single();
        var artifact=lockArtifact(run,revision,render,commit,hash,actor);
        objects.downloadVideoVerified(artifact.key(),artifact.sha(),artifact.bytes());
        if(!artifact.equals(lockArtifact(run,revision,render,commit,hash,actor)))throw denied("Reviewed artifact or approved inputs changed.");
        jdbc.sql("""
            insert into director_scene_review_lock(render_id,revision_id,actor_id,audit_id,artifact_sha256,receipt_kind)
            values(:render,:revision,:actor,:audit,:hash,:kind) on conflict do nothing
            """).param("render",render).param("revision",revision).param("actor",actor).param("audit",audit)
            .param("hash",hash).param("kind",artifact.receiptKind()).update();
        if(!jdbc.sql("select exists(select 1 from director_scene_review_lock where render_id=:render and revision_id=:revision and actor_id=:actor and artifact_sha256=:hash and receipt_kind=:kind)")
                .param("render",render).param("revision",revision).param("actor",actor).param("hash",hash).param("kind",artifact.receiptKind()).query(Boolean.class).single())throw denied("Another immutable visual review lock exists.");
        return status(run);
    }
    record Manifest(UUID original,UUID episode,String composition,String engine,String key,int frames,Map<String,Object> props){}
    static boolean compatible(JsonNode snapshot,JsonNode props){
        return snapshot.path("take").isTextual()&&snapshot.path("audio").isTextual()
            &&snapshot.path("audio").asText().matches("[a-f0-9]{64}")
            &&snapshot.path("take").asText().equals(props.path("voiceTakeId").asText())
            &&snapshot.path("audio").asText().equals(props.path("audioSha256").asText());
    }
    private Manifest inputs(Release release){
        if(release.episode()!=null){
            EpisodeWorkspaceService.requireRevisionDirector(jdbc,release.episode());
            String key=nativeIntake.lockDraftEpisode(release.episode());
            int revision=release.snapshot().path("shotRevision").asInt();
            var props=nativeIntake.reviewedInputs(release.episode(),key,release.shotKey(),revision,release.sha());
            return new Manifest(null,release.episode(),FactoryShotSceneCompiler.COMPOSITION,FactoryShotSceneCompiler.ENGINE,
                key+"-"+release.shotKey(),(Integer)props.get("durationInFrames"),props);
        }
        // Existing imported scenes retain their exact verified original render contract (including predecessor and cue inputs).
        // If no trusted original contract exists, refuse rather than invent timing or use another SHOT.
        return jdbc.sql("""
            select r.id,r.composition_id,r.engine_version,r.render_key,r.duration_in_frames,r.input_props::text
            from episode_package_shot s join episode_package_import p on p.id=s.package_id
            join remotion_render r on r.input_props->>'packageId'=p.id::text and r.input_props->>'shotKey'=s.shot_key
            join episode_package_voice_take take on take.shot_id=s.id and take.id::text=r.input_props->>'voiceTakeId'
              and take.storage_status='OBJECT_VERIFIED' and take.audio_sha256=r.input_props->>'audioSha256'
            join episode_factory_worker_capability cap on cap.source_commit=:commit and cap.reviewed_release_protocol
              and cap.build_checked and cap.last_heartbeat_at>now()-interval '120 seconds'
              and cap.bundled_scenes @> jsonb_build_array(p.episode_key||'-'||s.shot_key)
            where s.id=:shot and p.director_issuer=:issuer and p.director_subject=:subject
              and r.project_id=:project and r.episode_id is null and r.status='SUCCEEDED' and r.profile='REVIEW'
              and r.width=1920 and r.height=1080 and r.fps=30 and r.duration_in_frames between 1 and 9054
              and r.video_object_key is not null and r.video_sha256 ~ '^[0-9a-f]{64}$'
              and not (r.input_props ?? 'sourceRevisionId')
              and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
              and r.input_props->>'voiceTakeId'=:take and r.input_props->>'audioSha256'=:audio
              and r.composition_id ~ '^EP(004|005|006|007|0072)-SHOT[0-9]{2}-[A-Z0-9-]+-VISUAL$'
              and r.input_props->>'scriptRevision'=:scriptRevision
              and (cast(:locked as text) is null or r.id::text=:locked)
              and not exists(select 1 from episode_package_voice_request req where req.shot_id=s.id and req.status in ('IN_FLIGHT','UNCERTAIN'))
            order by r.finished_at desc nulls last limit 1
            """).param("shot",release.shot()).param("issuer",DirectorIdentity.requireDirector().issuer())
            .param("subject",DirectorIdentity.requireDirector().subject()).param("project",PROJECT_ID)
            .param("take",release.snapshot().path("take").asText()).param("audio",release.snapshot().path("audio").asText())
            .param("scriptRevision",release.snapshot().path("scriptRevision").asText()).param("commit",release.workerSha())
            .param("locked",release.snapshot().path("lock").asText(null))
            .query((r,n)->new Manifest(r.getObject(1,UUID.class),null,r.getString(2),r.getString(3),r.getString(4),r.getInt(5),
                mapper.convertValue(json(r.getString(6)),new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String,Object>>(){})))
            .optional().orElseThrow(()->denied("No verified original render contract for this approved imported SHOT. Render the original first."));
    }
    @Transactional
    public Map<String,Object> queue(UUID run,UUID revision,String commit,boolean confirmed,UUID audit){
        return queue(run,revision,commit,confirmed,audit,null);
    }
    @Transactional
    public Map<String,Object> queue(UUID run,UUID revision,String commit,boolean confirmed,UUID audit,Integer maximumFrames){
        String actor=DirectorIdentity.requireDirector().auditName();
        if(!enabled||!confirmed||revision==null||commit==null||!objects.writable()
                ||!jdbc.sql("select exists(select 1 from ai_control_engineering_audit where id=:audit and actor_id=:actor)")
                .param("audit",audit).param("actor",actor).query(Boolean.class).single())throw denied("Audited CPU approval and private storage required.");
        jdbc.sql("select pg_advisory_xact_lock(172031)").query((r,n)->true).single();
        if(jdbc.sql("""
            select exists(select 1 from universal_scene_version v join universal_scene_package_first_pass_origin o on o.stream_id=v.stream_id
                join universal_scene_stream s on s.id=v.stream_id where v.run_id=:run and s.actor_id=:actor)
            """).param("run",run).param("actor",actor).query(Boolean.class).single())
            return queueFirstPass(run,revision,commit,audit,maximumFrames);
        var release=ready(run,actor);
        if(!release.revision().equals(revision)||!release.sha().equals(commit))throw denied("Render selection changed.");
        var existing=jdbc.sql("select render_id from director_scene_render where release_id=:id").param("id",release.id()).query(UUID.class).optional();
        if(existing.isPresent())return status(run);
        if(jdbc.sql("select exists(select 1 from remotion_render where status in ('QUEUED','RUNNING')) or exists(select 1 from ai_engineering_release where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN'))")
                .query(Boolean.class).single())throw denied("Another production job is active.");
        var input=inputs(release);
        var props=new LinkedHashMap<>(input.props());
        if(!compatible(release.snapshot(),mapper.valueToTree(props)))throw denied("Approved voice changed.");
        props.remove("retryOf");props.put("sourceRevisionId",revision.toString());props.put("reviewedReleaseId",release.id().toString());
        props.put("expectedSourceCommit",release.workerSha());
        if(release.runtime()!=null){
            if(!"EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL".equals(input.composition())||release.digest()==null)
                throw denied("Dynamic scene scope changed.");
            props.put("dynamicRuntimeCommit",release.runtime());props.put("dynamicSceneCommit",commit);
            props.put("dynamicCandidateSha256",release.digest());
        }
        props.put("directorCpuApproved",true);props.put("previewOnly",false);
        if(input.frames()<1||input.frames()>9054)throw denied("Review frame limit exceeded.");
        if(!release.equals(ready(run,actor)))throw denied("Approved inputs changed.");
        storage.requireRenderHeadroom();
        UUID id=UUID.randomUUID();String manifest=serialize(props);
        String hash=FactoryShotSceneCompiler.sha256((input.engine()+"\n"+release.id()+"\n"+manifest).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        jdbc.sql("""
            insert into remotion_render(id,project_id,episode_id,composition_id,render_key,engine_version,input_props,render_hash,
              profile,status,width,height,fps,duration_in_frames,progress)
            values(:id,:project,:episode,:composition,:key,:engine,cast(:manifest as jsonb),:hash,'REVIEW','QUEUED',1920,1080,30,:frames,0)
            """).param("id",id).param("project",PROJECT_ID).param("episode",input.episode()).param("composition",input.composition())
            .param("key",input.key()).param("engine",input.engine()).param("manifest",manifest).param("hash",hash).param("frames",input.frames()).update();
        jdbc.sql("""
            insert into director_scene_render(render_id,release_id,revision_id,actor_id,audit_id,original_render_id,manifest)
            values(:id,:release,:revision,:actor,:audit,:original,cast(:manifest as jsonb))
            """).param("id",id).param("release",release.id()).param("revision",revision).param("actor",actor).param("audit",audit)
            .param("original",input.original()).param("manifest",manifest).update();
        return status(run);
    }

    private record FirstPassRender(UUID stream,UUID version,UUID shot,int frames,String manifest){}
    private Map<String,Object> queueFirstPass(UUID run,UUID revision,String commit,UUID audit,Integer maximumFrames){
        var actor=DirectorIdentity.requireDirector();
        if(maximumFrames==null||maximumFrames<2||maximumFrames>9054||!commit.matches("[a-f0-9]{40}"))
            throw denied("Explicit bounded first-pass CPU approval required.");
        var existing=jdbc.sql("""
            select q.render_id from universal_scene_render_receipt q join universal_scene_version v
              on v.id=q.version_id and v.stream_id=q.stream_id
            join universal_scene_first_pass_cpu_approval a on a.render_id=q.render_id
            where v.run_id=:run and v.source_revision_id=:revision and v.root_commit=:commit and q.actor_id=:actor
            """).param("run",run).param("revision",revision).param("commit",commit).param("actor",actor.auditName())
            .query(UUID.class).optional();
        if(existing.isPresent())return status(run);
        if(jdbc.sql("select exists(select 1 from remotion_render where status in ('QUEUED','RUNNING')) or exists(select 1 from ai_engineering_release where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN')) or exists(select 1 from director_scene_release where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN'))")
                .query(Boolean.class).single())throw denied("Another production job is active.");
        var h=jdbc.sql("""
            select h.stream_id,h.version_id,h.shot_id,h.frames,(h.graph_inputs||jsonb_build_object('maximumFrames',:maximum))::text
            from universal_scene_first_pass_reviewed_head h where h.run_id=:run and h.source_revision_id=:revision
              and h.root_commit=:commit and h.actor_id=:actor and h.director_issuer=:issuer and h.director_subject=:subject
              and h.frames<=:maximum and exists(select 1 from episode_factory_worker_capability cap
                where cap.source_commit=h.root_commit and cap.build_checked and cap.universal_scene_build_checked
                  and cap.reviewed_release_protocol and cap.reviewed_baseline and cap.last_heartbeat_at>now()-interval '120 seconds')
            """).param("run",run).param("revision",revision).param("commit",commit).param("actor",actor.auditName())
            .param("issuer",actor.issuer()).param("subject",actor.subject()).param("maximum",maximumFrames)
            .query((r,i)->new FirstPassRender(r.getObject(1,UUID.class),r.getObject(2,UUID.class),r.getObject(3,UUID.class),r.getInt(4),r.getString(5)))
            .optional().orElseThrow(()->denied("Current independently reviewed first-pass head required."));
        jdbc.sql("select id from episode_package_shot where id=:shot for update").param("shot",h.shot()).query(UUID.class).single();
        storage.requireRenderHeadroom();
        UUID id=UUID.randomUUID();
        String hash=FactoryShotSceneCompiler.sha256(("AT_FACTORY_REVISION_SHOT_V1\n"+h.version()+"\n"+h.manifest()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        jdbc.sql("""
            insert into remotion_render(id,project_id,composition_id,render_key,engine_version,input_props,render_hash,
                profile,status,width,height,fps,duration_in_frames,progress)
            values(:id,:project,'AT-FACTORY-REVISION-SHOT',:key,'AT_FACTORY_REVISION_SHOT_V1',cast(:manifest as jsonb),:hash,
                'REVIEW','QUEUED',1920,1080,30,:frames,0)
            """).param("id",id).param("project",PROJECT_ID).param("key",h.version().toString()).param("manifest",h.manifest())
            .param("hash",hash).param("frames",h.frames()).update();
        jdbc.sql("""
            insert into universal_scene_render_receipt(render_id,stream_id,version_id,actor_id,actor_issuer,actor_subject,manifest)
            values(:id,:stream,:version,:actor,:issuer,:subject,cast(:manifest as jsonb))
            """).param("id",id).param("stream",h.stream()).param("version",h.version()).param("actor",actor.auditName())
            .param("issuer",actor.issuer()).param("subject",actor.subject()).param("manifest",h.manifest()).update();
        jdbc.sql("""
            insert into universal_scene_first_pass_cpu_approval(render_id,version_id,audit_id,maximum_frames)
            values(:id,:version,:audit,:maximum)
            """).param("id",id).param("version",h.version()).param("audit",audit).param("maximum",maximumFrames).update();
        if(!jdbc.sql("select universal_scene_first_pass_render_admitted(:id,cast(:manifest as jsonb),false)")
                .param("id",id).param("manifest",h.manifest()).query(Boolean.class).single())throw denied("Exact first-pass admission failed.");
        return status(run);
    }
}
