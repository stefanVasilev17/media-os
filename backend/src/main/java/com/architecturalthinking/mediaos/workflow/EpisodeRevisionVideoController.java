package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.StorageHealthService;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static com.architecturalthinking.mediaos.workflow.FactoryShotSceneCompiler.COMPOSITION;
import static com.architecturalthinking.mediaos.workflow.FactoryShotSceneCompiler.ENGINE;
import static com.architecturalthinking.mediaos.workflow.ProductionOverviewService.PROJECT_ID;

@RestController
@RequestMapping("/api/v1/episodes/{episodeId}/shot-revisions/{shotKey}/render-video")
public class EpisodeRevisionVideoController {
    private static final String RUN_COLUMNS = "id,status,progress,error,video_object_key,video_sha256,input_props::text as manifest";
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final EpisodeWorkspaceService episodes;
    private final ShotRevisionService revisions;
    private final MediaObjectStore objects;
    private final StorageHealthService storage;
    private final boolean enabled;
    private final String source;
    @Value("${mediaos.remotion.universal-scene-render-enabled:false}")
    private boolean universalRenderEnabled;

    public EpisodeRevisionVideoController(JdbcClient jdbc, ObjectMapper mapper, EpisodeWorkspaceService episodes,
            ShotRevisionService revisions, MediaObjectStore objects, StorageHealthService storage,
            @Value("${mediaos.remotion.revision-video-enabled:false}") boolean enabled,
            @Value("${mediaos.remotion.revision-video-source-commit:}") String source) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.episodes = episodes;
        this.revisions = revisions;
        this.objects = objects;
        this.storage = storage;
        this.enabled = enabled;
        this.source = source;
    }

    public record Request(@Min(1) int shotRevision, @NotBlank String decision,
                          @NotBlank @Size(min = 10, max = 1200) String directorNote, UUID retryOf,
                          UUID sourceRevisionId, String expectedSourceCommit, UUID universalVersionId) {
        public Request(int shotRevision, String decision, String directorNote, UUID retryOf, UUID sourceRevisionId, String expectedSourceCommit) {
            this(shotRevision,decision,directorNote,retryOf,sourceRevisionId,expectedSourceCommit,null);
        }
        public Request(int shotRevision, String decision, String directorNote, UUID retryOf) {
            this(shotRevision, decision, directorNote, retryOf, null, null);
        }
    }
    private record Voice(UUID id, byte[] audio, String alignment, String type) {}

    @GetMapping
    public Map<String, Object> history(@PathVariable UUID episodeId, @PathVariable String shotKey) {
        EpisodeWorkspaceService.requireRevisionDirector(jdbc, episodeId);
        validateShot(shotKey);
        episodes.episode(episodeId);
        var runs = jdbc.sql("select " + RUN_COLUMNS + """
                 ,exists(select 1 from episode_revision_video_lock l where l.render_id=remotion_render.id) as video_locked
                 from remotion_render where project_id=:project and episode_id=:episode
                   and engine_version=:engine and composition_id=:composition and input_props->>'workspaceShotKey'=:shot
                 order by created_at desc,id desc
                """).param("project", PROJECT_ID).param("episode", episodeId).param("engine", ENGINE)
                .param("composition", COMPOSITION).param("shot", shotKey).query((row, n) -> run(row, row.getBoolean("video_locked"))).list();
        boolean workerReady = ready() && workerReady();
        var result=new LinkedHashMap<String,Object>();
        var graphHead=graphHead(episodeId,shotKey,DirectorIdentity.requireDirector().auditName());
        boolean graphReady=graphHead!=null && workerReady && universalRenderEnabled && universalWorkerReady()
                && jdbc.sql("""
                    select exists(select 1 from universal_scene_reviewed_head h
                      where h.version_id=:version and h.current_snapshot=h.input_snapshot and h.root_commit=:source)
                    """).param("version",graphHead).param("source",source).query(Boolean.class).single();
        result.put("enabled",graphHead==null?workerReady:graphReady);
        result.put("workerReady",workerReady);
        result.put("runs",runs);
        if(graphHead!=null){result.put("universalVersionId",graphHead);result.put("universalRenderReady",graphReady);}
        return result;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    public Map<String, Object> queue(@PathVariable UUID episodeId, @PathVariable String shotKey,
                                     @Valid @RequestBody Request request) {
        var actor = DirectorIdentity.requireDirector();
        EpisodeWorkspaceService.requireRevisionDirector(jdbc, episodeId);
        validateShot(shotKey);
        if (request.sourceRevisionId() != null)
            throw conflict("Selected coding revisions cannot render without isolated validation and an approved Worker release.");
        if (request.expectedSourceCommit() != null && !source.equals(request.expectedSourceCommit()))
            throw conflict("The requested render commit does not match the configured source.");
        if (!ready()) throw conflict("Revision video intake requires episode writes, an attested source and writable MP4 storage.");
        if (!workerReady()) throw conflict("No fresh Worker capability for the configured render commit.");
        if (!"DIRECTOR_APPROVE_VIDEO_RENDER".equals(request.decision()) || request.directorNote().trim().length() < 10)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Explicit Director approval and a render note are required.");
        String episodeKey = lockDraftEpisode(episodeId);
        revisions.requirePreviousVideoLocked(episodeId, shotKey);
        rejectLocked(episodeId, shotKey);
        lockUniversalScene();
        UUID graphHead=graphHead(episodeId,shotKey,actor.auditName());
        if(!java.util.Objects.equals(graphHead,request.universalVersionId()))
            throw conflict("The exact selected universal graph version is required; no legacy render fallback.");
        var props = approvedInputs(episodeId, episodeKey, shotKey, request.shotRevision(), source);
        if(graphHead!=null){
            if(!universalRenderEnabled||!universalWorkerReady())throw conflict("Universal renderer capability is not verified.");
            attachReviewedGraph(episodeId,shotKey,actor.auditName(),graphHead,props);
        }
        if (request.retryOf() != null) {
            Boolean failed = jdbc.sql("""
                    select exists(select 1 from remotion_render where id=:id and project_id=:project
                      and episode_id=:episode and composition_id=:composition and engine_version=:engine
                      and status='FAILED' and input_props - 'retryOf'=cast(:manifest as jsonb))
                    """).param("id", request.retryOf()).param("project", PROJECT_ID).param("episode", episodeId)
                    .param("composition", COMPOSITION).param("engine", ENGINE).param("manifest", json(props))
                    .query(Boolean.class).single();
            if (!Boolean.TRUE.equals(failed)) throw conflict("Retry requires a failed render with the same approved inputs.");
            props.put("retryOf", request.retryOf());
        }
        String manifest = json(props);
        // The episode row serializes writers; the existing project/render_hash unique index is the final guard.
        String hash = digest(ENGINE + "\n" + episodeId + "\n" + canonicalJson(manifest));
        var existing = jdbc.sql("select " + RUN_COLUMNS + " from remotion_render where project_id=:project and render_hash=:hash")
                .param("project", PROJECT_ID).param("hash", hash).query((row, n) -> run(row, false)).optional();
        if (existing.isPresent()) {
            if(graphHead!=null&&!graphAdmitted((UUID)existing.get().get("renderId"),manifest,false))
                throw conflict("Existing graph render receipt is no longer current.");
            return existing.get();
        }
        if (Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render where episode_id=:episode and composition_id=:composition
                  and input_props->>'workspaceShotKey'=:shot and status in ('QUEUED','RUNNING'))
                """).param("episode", episodeId).param("composition", COMPOSITION).param("shot", shotKey)
                .query(Boolean.class).single())) throw conflict("A revision render is already active for this SHOT.");
        storage.requireRenderHeadroom();
        UUID id = UUID.randomUUID();
        var result = jdbc.sql("""
                insert into remotion_render(id,project_id,episode_id,composition_id,render_key,engine_version,
                  input_props,render_hash,profile,status,width,height,fps,duration_in_frames,progress)
                values(:id,:project,:episode,:composition,:key,:engine,cast(:manifest as jsonb),:hash,
                  'REVIEW','QUEUED',1920,1080,30,:frames,0)
                returning
                """ + RUN_COLUMNS).param("id", id).param("project", PROJECT_ID).param("episode", episodeId)
                .param("composition", COMPOSITION).param("key", episodeKey + "-" + props.get("shotKey") + "-V" + request.shotRevision())
                .param("engine", ENGINE).param("manifest", manifest).param("hash", hash)
                .param("frames", props.get("durationInFrames")).query((row, n) -> run(row, false)).single();
        jdbc.sql("""
                insert into episode_workspace_event(id,episode_id,stage_key,event_type,revision,note,actor_issuer,actor_subject)
                values(:event,:episode,'VISUAL','REVISION_VIDEO_RENDER_QUEUED',:revision,:note,:issuer,:subject)
                """).param("event", UUID.randomUUID()).param("episode", episodeId).param("revision", request.shotRevision())
                .param("note", id + ": " + request.directorNote().trim()).param("issuer", actor.issuer())
                .param("subject", actor.subject()).update();
        if(graphHead!=null){
            jdbc.sql("""
                insert into universal_scene_render_receipt(render_id,stream_id,version_id,actor_id,actor_issuer,actor_subject,manifest)
                values(:render,cast(:stream as uuid),:version,:actor,:issuer,:subject,cast(:manifest as jsonb))
                """).param("render",id).param("stream",props.get("universalStreamId")).param("version",graphHead)
                .param("actor",actor.auditName()).param("issuer",actor.issuer()).param("subject",actor.subject())
                .param("manifest",manifest).update();
            if(!graphAdmitted(id,manifest,false))throw conflict("Graph render receipt failed exact admission.");
        }
        return result;
    }

    private UUID graphHead(UUID episode,String shot,String actor){
        return jdbc.sql("""
            select head_version,actor_id from universal_scene_stream
            where native_episode_id=:episode and native_shot_key=:shot and head_version is not null
            """).param("episode",episode).param("shot",shot).query((r,i)->{
                if(!actor.equals(r.getString(2)))throw conflict("Graph stream ownership differs from the verified Director.");
                return r.getObject(1,UUID.class);
            }).optional().orElse(null);
    }
    void lockUniversalScene(){jdbc.sql("select pg_advisory_xact_lock(172031)").query((r,i)->true).single();}
    private boolean universalWorkerReady(){
        return jdbc.sql("""
            select exists(select 1 from episode_factory_worker_capability where source_commit=:sha
              and build_checked and universal_scene_build_checked and last_heartbeat_at>=now()-interval '120 seconds')
            """).param("sha",source).query(Boolean.class).single();
    }
    private void attachReviewedGraph(UUID episode,String shot,String actor,UUID version,Map<String,Object> inputs){
        String graph=jdbc.sql("""
            select graph_inputs::text from universal_scene_reviewed_head h
            where h.native_episode_id=:episode and h.native_shot_key=:shot and h.actor_id=:actor and h.version_id=:version
              and h.current_snapshot=h.input_snapshot and h.root_commit=:source
              and h.voice_take_id=:take and h.voice_sha256=:audio and h.frames=:frames
              and h.cues_json::jsonb=cast(:cues as jsonb)
              and not exists(select 1 from universal_scene_edit_grant g join ai_engineering_run r on r.id=g.run_id
                  where g.stream_id=h.stream_id and r.state in ('QUEUED','RUNNING','UNCERTAIN'))
            """).param("episode",episode).param("shot",shot).param("actor",actor).param("version",version)
            .param("source",source).param("take",inputs.get("voiceTakeId")).param("audio",inputs.get("audioSha256"))
            .param("frames",inputs.get("durationInFrames")).param("cues",json(inputs.get("verifiedCues")))
            .query(String.class).optional().orElseThrow(()->conflict("Current independently reviewed graph and exact timing required."));
        addGraphFields(inputs,graph);
    }
    private void addGraphFields(Map<String,Object> inputs,String json){
        try{
            inputs.putAll(mapper.readValue(json,new com.fasterxml.jackson.core.type.TypeReference<Map<String,Object>>(){}));
        }catch(com.fasterxml.jackson.core.JsonProcessingException e){throw new IllegalStateException("Invalid trusted graph manifest",e);}
    }
    boolean graphAdmitted(UUID render,String manifest,boolean allowLocked){
        return jdbc.sql("select universal_scene_render_admitted(:render,cast(:manifest as jsonb),:locked)")
            .param("render",render).param("manifest",manifest).param("locked",allowLocked).query(Boolean.class).single();
    }
    void restoreGraphInputs(UUID render,String manifest,Map<String,Object> expected){
        boolean graph=jdbc.sql("select universal_scene_render_required(:render,cast(:manifest as jsonb))")
            .param("render",render).param("manifest",manifest).query(Boolean.class).single();
        if(!graph)return;
        if(!graphAdmitted(render,manifest,true))throw conflict("Exact reviewed universal graph receipt is no longer current.");
        String fields=jdbc.sql("""
            select jsonb_object_agg(k,value)::text from universal_scene_render_receipt q,
              lateral jsonb_each(q.manifest) f(k,value)
            where q.render_id=:render and left(k,9)='universal'
            """).param("render",render).query(String.class).single();
        addGraphFields(expected,fields);
    }

    String lockDraftEpisode(UUID episodeId) {
        String episodeKey = jdbc.sql("""
                select episode_number from episode where id=:id and project_id=:project and status='DRAFT' for update
                """).param("id", episodeId).param("project", PROJECT_ID).query(String.class).optional()
                .orElseThrow(() -> conflict("Revision video requires a DRAFT episode in this workspace."));
        if (!episodeKey.matches("EP[0-9]{3}") || Integer.parseInt(episodeKey.substring(2)) < 9)
            throw conflict("Revision video is only enabled for new EP009+ episodes.");

        return episodeKey;
    }

    /** Internal read/compile path used by new universal draft initialization under the episode lock. */
    Map<String,Object> universalInitialInputs(UUID episodeId,String shotKey,String commit){
        EpisodeWorkspaceService.requireRevisionDirector(jdbc,episodeId);
        validateShot(shotKey);
        String episodeKey=lockDraftEpisode(episodeId);
        rejectLocked(episodeId,shotKey);
        var approved=revisions.context(episodeId,shotKey).approved();
        if(approved==null)throw conflict("Approved SHOT revision required.");
        return reviewedInputs(episodeId,episodeKey,shotKey,approved.revision(),commit);
    }

    Map<String,Object> reviewedInputs(UUID episodeId,String episodeKey,String shotKey,int revision,String commit){
        revisions.requirePreviousVideoLocked(episodeId,shotKey);
        return approvedInputs(episodeId,episodeKey,shotKey,revision,commit);
    }

    Map<String,Object> approvedInputs(UUID episodeId, String episodeKey, String shotKey, int revision, String sourceCommit) {
        var stages = episodes.stages(episodeId);
        for (String key : new String[]{"RESEARCH", "SCRIPT", "SCENE"}) {
            if (stages.stream().noneMatch(s -> key.equals(s.get("stageKey")) && "LOCKED".equals(s.get("status"))))
                throw conflict("Director LOCK of " + key + " is required.");
        }
        var context = revisions.context(episodeId, shotKey);
        var approved = context.approved();
        if (approved == null || context.draft() != null || approved.revision() != revision
                || approved.scriptRevision() != context.scriptRevision())
            throw conflict("Only the active Director-LOCKED SHOT revision can be rendered.");
        var plan = ShotRevisionAgentController.lockedVisualPlan(stages, shotKey);
        Voice voice = jdbc.sql("""
                select id,audio,generated_alignment::text,content_type,storage_status,audio_object_key,audio_sha256,audio_size_bytes from episode_revision_voice_take
                where episode_id=:episode and shot_key=:shot and approved_at is not null
                  and id=(select take_id from episode_revision_effective_voice
                           where episode_id=:episode and shot_key=:shot and target_revision=:revision)
                """).param("episode", episodeId).param("shot", shotKey).param("revision", approved.revision())
                .query((rs, n) -> new Voice(rs.getObject(1, UUID.class), RevisionVoiceMedia.from(rs).read(objects), rs.getString(3), rs.getString(4)))
                .optional().orElseThrow(() -> conflict("Director-approved voice for this SHOT revision is required."));
        if (!"audio/wav".equals(voice.type())) throw conflict("Director-approved PCM WAV is required for revision video.");
        var scene = FactoryShotSceneCompiler.compile(mapper, approved.visualDirection(), voice.audio(), voice.alignment());
        var props = new LinkedHashMap<String, Object>();
        props.put("episodeKey", episodeKey);
        props.put("shotKey", shotKey.replace(" ", ""));
        props.put("workspaceShotKey", shotKey);
        props.put("shotRevision", approved.revision());
        props.put("scriptRevision", context.scriptRevision());
        props.put("visualPlanRevision", plan.revision());
        props.put("visualPlanFingerprint", plan.fingerprint());
        props.put("voiceTakeId", voice.id());
        props.put("audioSha256", FactoryShotSceneCompiler.sha256(voice.audio()));
        props.put("alignmentSha256", digest(voice.alignment()));
        props.put("narrationSha256", digest(approved.narration()));
        props.put("visualDirectionSha256", digest(approved.visualDirection()));
        props.put("nativeBeats", scene.nativeBeats());
        props.put("verifiedCues", scene.verifiedCues());
        props.put("durationInFrames", scene.durationInFrames());
        props.put("expectedSourceCommit", sourceCommit);
        return props;
    }

    void rejectLocked(UUID episodeId, String shotKey) {
        if (Boolean.TRUE.equals(jdbc.sql("""
            select exists(select 1 from episode_revision_video_lock where episode_id=:episode and shot_key=:shot)
            """).param("episode", episodeId).param("shot", shotKey).query(Boolean.class).single()))
            throw conflict("This SHOT already has an immutable Video LOCK.");
    }

    private boolean workerReady() {
        return jdbc.sql("""
                select exists(select 1 from episode_factory_worker_capability
                  where source_commit=:sha and build_checked
                    and last_heartbeat_at>=now()-interval '120 seconds')
                """).param("sha", source).query(Boolean.class).single();
    }

    boolean ready() {
        return enabled && episodes.writesEnabled() && source.matches("[0-9a-f]{40}") && objects.writable();
    }

    private Map<String, Object> run(ResultSet row, boolean videoLocked) throws SQLException {
        var run = new LinkedHashMap<String, Object>();
        var id = row.getObject("id", UUID.class);
        var status = row.getString("status");
        try {
            var manifest = mapper.readTree(row.getString("manifest"));
            for (String key : new String[]{"shotRevision", "scriptRevision", "visualPlanRevision"})
                run.put(key, manifest.path(key).asInt());
            if(manifest.hasNonNull("universalVersionId"))run.put("universalVersionId",manifest.path("universalVersionId").asText());
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new SQLException("Invalid revision render manifest", ex);
        }
        run.put("renderId", id);
        run.put("status", status);
        run.put("progress", row.getInt("progress"));
        if (row.getString("error") != null) run.put("error", row.getString("error"));
        if ("SUCCEEDED".equals(status) && row.getString("video_object_key") != null)
            run.put("videoUrl", "/api/v1/remotion/renders/" + id + "/video");
        if (row.getString("video_sha256") != null) run.put("artifactSha256", row.getString("video_sha256"));
        run.put("videoLocked", videoLocked);
        return run;
    }

    private String canonicalJson(String manifest) {
        return jdbc.sql("select cast(:manifest as jsonb)::text").param("manifest", manifest).query(String.class).single();
    }

    private String json(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (com.fasterxml.jackson.core.JsonProcessingException error) { throw new IllegalStateException(error); }
    }

    private static String digest(String value) {
        return FactoryShotSceneCompiler.sha256(value.getBytes(StandardCharsets.UTF_8));
    }

    private static void validateShot(String key) {
        if (!key.matches("SHOT (0[1-9]|[1-9][0-9])"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid SHOT key.");
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
