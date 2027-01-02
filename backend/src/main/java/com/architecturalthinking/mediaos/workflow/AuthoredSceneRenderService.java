package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.control.PackageFirstPassTiming;
import com.architecturalthinking.mediaos.remotion.StorageHealthService;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.system.RetiredEpisodes;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.architecturalthinking.mediaos.workflow.ProductionOverviewService.PROJECT_ID;

/**
 * One private review render path for hand-written Remotion scenes of any imported episode SHOT.
 * Nothing here is specific to an episode: voice, cues, predecessor and LOCK state are read from the
 * database (V181/V189) and the scene is the ShotNNGeneratedScene compiled into the current worker.
 */
@Service
public class AuthoredSceneRenderService {
    static final int MAX_FRAMES = 9054;
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final EpisodePackageCueTimingVerifier verifier;
    private final MediaObjectStore objects;
    private final StorageHealthService storage;

    public AuthoredSceneRenderService(JdbcClient jdbc, ObjectMapper mapper, EpisodePackageCueTimingVerifier verifier,
            MediaObjectStore objects, StorageHealthService storage) {
        this.jdbc = jdbc; this.mapper = mapper; this.verifier = verifier; this.objects = objects; this.storage = storage;
    }

    public record RenderRequest(UUID requestId, String expectedSourceCommit, UUID expectedVoiceTakeId,
            Integer maximumFrames, Boolean confirmCpuRender) {}
    public record State(boolean available, boolean ready, boolean locked, String shotKey, String sourceCommit,
            String voiceTakeId, int durationInFrames, List<Map<String, Object>> cues, List<String> blockers,
            Map<String, Object> render) {}
    record Input(UUID take, String narration, String story, String alignment, BigDecimal seconds, int shotIndex) {}
    record Plan(String commit, Input input, int frames, List<Map<String, Object>> cues, List<String> blockers) {}

    private static ResponseStatusException denied(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }

    private UUID shot(UUID packageId, String shotKey) {
        var actor = DirectorIdentity.requireDirector();
        return jdbc.sql("""
            select s.id from episode_package_shot s join episode_package_import p on p.id=s.package_id
            where p.id=:package and s.shot_key=:shot and p.director_issuer=:issuer and p.director_subject=:subject
              and p.episode_key not in\s""" + RetiredEpisodes.SQL_LIST)
            .param("package", packageId).param("shot", shotKey).param("issuer", actor.issuer())
            .param("subject", actor.subject()).query(UUID.class).optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Director-owned SHOT was not found."));
    }

    /** The commit of the newest live worker whose verified bundle contains this exact scene. */
    public String workerCommit(UUID shot) {
        return jdbc.sql("""
            select c.source_commit from episode_factory_worker_capability c
            join episode_package_shot s on s.id=:shot join episode_package_import p on p.id=s.package_id
            where c.bundled_scenes @> jsonb_build_array(p.episode_key||'-'||s.shot_key)
              and c.build_checked and c.universal_scene_build_checked and c.reviewed_baseline and c.reviewed_release_protocol
              and c.last_heartbeat_at>now()-interval '120 seconds'
            order by c.last_heartbeat_at desc limit 1
            """).param("shot", shot).query(String.class).optional().orElse(null);
    }

    /** Used by the Director's click and by Render all, which acts on the identity stored in its approval. */
    public Plan plan(UUID shot, String actor) {
        var blockers = new ArrayList<String>();
        String commit = workerCommit(shot);
        if (commit == null) blockers.add("SCENE_NOT_IN_LIVE_WORKER");
        Input in = jdbc.sql("""
            select voice_take_id,narration,story,alignment,duration_seconds,shot_index
            from universal_scene_package_first_pass_inputs where shot_id=:shot and actor_id=:actor
            """).param("shot", shot).param("actor", actor)
            .query((r, n) -> new Input(r.getObject(1, UUID.class), r.getString(2), r.getString(3), r.getString(4),
                r.getBigDecimal(5), r.getInt(6))).optional().orElse(null);
        int frames = 0;
        List<Map<String, Object>> cues = List.of();
        if (in == null) {
            // One SQL contract covers: approved script, approved current Take, no open paid voice call,
            // and an unbroken chain of LOCKED predecessors.
            blockers.add("APPROVED_VOICE_AND_LOCKED_PREDECESSORS_REQUIRED");
        } else {
            try {
                var timeline = timeline(in);
                frames = timeline.durationInFrames();
                cues = timeline.factoryCues();
            } catch (IllegalArgumentException invalid) {
                blockers.add("VOICE_CUES_NOT_VERIFIED:" + invalid.getMessage());
            }
            if (frames > MAX_FRAMES) blockers.add("SHOT_TOO_LONG");
        }
        if (!objects.writable()) blockers.add("PRIVATE_VIDEO_STORAGE_NOT_WRITABLE");
        return new Plan(commit, in, frames, cues, List.copyOf(blockers));
    }

    public PackageFirstPassTiming.Timeline timeline(Input in) {
        return verifier.firstPassTimeline(in.narration(), in.story(), in.alignment(), in.seconds(), in.shotIndex() == 1 ? 0 : 54);
    }

    private Map<String, Object> latest(UUID shot) {
        return jdbc.sql("""
            select r.id,r.status,r.progress,r.error,a.source_commit,r.duration_in_frames,r.video_object_key is not null,
                   exists(select 1 from episode_director_shot_lock k join episode_package_shot s on s.id=a.shot_id
                          where k.package_id=s.package_id and k.shot_key=s.shot_key and k.render_id=r.id)
            from authored_scene_render_receipt a join remotion_render r on r.id=a.render_id
            where a.shot_id=:shot and a.actor_id=:actor order by a.created_at desc,a.render_id desc limit 1
            """).param("shot", shot).param("actor", DirectorIdentity.requireDirector().auditName()).query((r, n) -> {
                Map<String, Object> out = new LinkedHashMap<>();
                String id = r.getString(1), status = r.getString(2);
                out.put("renderId", id); out.put("status", status); out.put("progress", r.getInt(3));
                if (r.getString(4) != null) out.put("error", r.getString(4));
                out.put("sourceCommit", r.getString(5)); out.put("durationInFrames", r.getInt(6));
                out.put("locked", r.getBoolean(8));
                if ("SUCCEEDED".equals(status) && r.getBoolean(7)) out.put("videoUrl", "/api/v1/remotion/renders/" + id + "/video");
                return out;
            }).optional().orElse(null);
    }

    public State state(UUID packageId, String shotKey) {
        UUID shot = shot(packageId, shotKey);
        boolean locked = jdbc.sql("""
            select exists(select 1 from episode_director_shot_lock where package_id=:package and shot_key=:shot)
            """).param("package", packageId).param("shot", shotKey).query(Boolean.class).single();
        var render = latest(shot);
        Plan plan = plan(shot, DirectorIdentity.requireDirector().auditName());
        // While Render all is open it owns the unlocked SHOTs; two paths must never pay for the same one.
        List<String> blockers = locked ? List.of("SHOT_ALREADY_LOCKED") : renderAllOpen(packageId) ? List.of("RENDER_ALL_OPEN") : plan.blockers();
        return new State(plan.commit() != null || render != null, blockers.isEmpty(), locked, shotKey,
                plan.commit(), plan.input() == null ? null : plan.input().take().toString(), plan.frames(), plan.cues(),
                blockers, render);
    }

    /** Exactly one explicitly approved CPU review render. Never generates voice, never retries, never LOCKs. */
    @Transactional
    public State queue(UUID packageId, String shotKey, RenderRequest request, UUID audit) {
        var actor = DirectorIdentity.requireDirector();
        if (request == null || request.requestId() == null || !Boolean.TRUE.equals(request.confirmCpuRender()) || audit == null
                || request.maximumFrames() == null || request.maximumFrames() < 2 || request.maximumFrames() > MAX_FRAMES)
            throw denied("Explicit bounded Director CPU approval is required.");
        jdbc.sql("select pg_advisory_xact_lock(172031)").query((r, n) -> true).single();
        UUID shot = shot(packageId, shotKey);
        jdbc.sql("select id from episode_package_shot where id=:shot for update").param("shot", shot).query(UUID.class).single();
        // A repeated click or a lost response returns the original job instead of charging CPU twice.
        if (jdbc.sql("select exists(select 1 from authored_scene_render_receipt where request_id=:request and shot_id=:shot and actor_id=:actor)")
                .param("request", request.requestId()).param("shot", shot).param("actor", actor.auditName())
                .query(Boolean.class).single()) return state(packageId, shotKey);
        State before = state(packageId, shotKey);
        if (!before.ready()) throw denied("Not ready to render: " + String.join(", ", before.blockers()));
        if (!before.sourceCommit().equals(request.expectedSourceCommit())
                || request.expectedVoiceTakeId() == null || !before.voiceTakeId().equals(request.expectedVoiceTakeId().toString())
                || before.durationInFrames() > request.maximumFrames())
            throw denied("The scene source, approved voice or length changed. Refresh before approving.");
        if (jdbc.sql("""
            select exists(select 1 from authored_scene_render_receipt a join remotion_render r on r.id=a.render_id
              where a.shot_id=:shot and a.source_commit=:commit and a.voice_take_id=:take and r.status='SUCCEEDED')
            """).param("shot", shot).param("commit", before.sourceCommit()).param("take", request.expectedVoiceTakeId())
                .query(Boolean.class).single())
            throw denied("This exact scene version is already rendered. Review the existing video.");
        if (productionBusy()) throw denied("Another production job is active.");
        insert(shot, actor.auditName(), request.requestId(), audit, null, before.sourceCommit(), before.cues(),
                before.durationInFrames(), request.maximumFrames());
        return state(packageId, shotKey);
    }

    public boolean renderAllOpen(UUID packageId) {
        return jdbc.sql("select exists(select 1 from render_all_run where package_id=:package and state in ('RUNNING','STOPPED','REVIEW'))")
                .param("package", packageId).query(Boolean.class).single();
    }

    public boolean productionBusy() {
        return jdbc.sql("""
            select exists(select 1 from remotion_render where status in ('QUEUED','RUNNING'))
              or exists(select 1 from ai_engineering_release where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN'))
              or exists(select 1 from director_scene_release where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN'))
            """).query(Boolean.class).single();
    }

    /** Queues one CPU job with its immutable receipt. The caller holds the production lock and a Director approval. */
    public UUID insert(UUID shot, String actor, UUID request, UUID audit, UUID run, String commit, List<Map<String, Object>> cues,
            int frames, int maximum) {
        storage.requireRenderHeadroom();
        String manifest = jdbc.sql("select authored_scene_manifest(:shot,:actor,cast(:cues as jsonb),:commit,:maximum)::text")
                .param("shot", shot).param("actor", actor).param("cues", json(cues))
                .param("commit", commit).param("maximum", maximum)
                .query(String.class).optional().orElseThrow(() -> denied("Approved SHOT inputs changed."));
        UUID id = UUID.randomUUID();
        String hash = FactoryShotSceneCompiler.sha256(
                ("AT_AUTHORED_SCENE_V1\n" + request + "\n" + manifest).getBytes(StandardCharsets.UTF_8));
        jdbc.sql("""
            insert into remotion_render(id,project_id,composition_id,render_key,engine_version,input_props,render_hash,
                profile,status,width,height,fps,duration_in_frames,progress)
            values(:id,:project,'AT-FACTORY-REVISION-SHOT',:key,'AT_FACTORY_REVISION_SHOT_V1',cast(:manifest as jsonb),:hash,
                'REVIEW','QUEUED',1920,1080,30,:frames,0)
            """).param("id", id).param("project", PROJECT_ID).param("key", "authored-" + request)
            .param("manifest", manifest).param("hash", hash).param("frames", frames).update();
        jdbc.sql("""
            insert into authored_scene_render_receipt(render_id,shot_id,request_id,audit_id,actor_id,actor_issuer,actor_subject,
                source_commit,voice_take_id,frames,maximum_frames,input_manifest,manifest,run_id)
            select :id,c.shot_id,:request,:audit,c.actor_id,c.director_issuer,c.director_subject,:commit,c.voice_take_id,
                :frames,:maximum,c.input_manifest,cast(:manifest as jsonb),cast(:run as uuid)
            from universal_scene_package_first_pass_inputs c where c.shot_id=:shot and c.actor_id=:actor
            """).param("id", id).param("run", run, java.sql.Types.OTHER).param("request", request).param("audit", audit)
            .param("commit", commit).param("frames", frames)
            .param("maximum", maximum).param("manifest", manifest).param("shot", shot)
            .param("actor", actor).update();
        if (!jdbc.sql("select authored_scene_render_admitted(:id,cast(:manifest as jsonb),false)")
                .param("id", id).param("manifest", manifest).query(Boolean.class).single())
            throw denied("Exact scene render admission failed.");
        return id;
    }

    private String json(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (JsonProcessingException impossible) { throw denied("Invalid cue timeline."); }
    }
}
