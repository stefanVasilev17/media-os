package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.StorageHealthService;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.system.RetiredEpisodes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Renders the remaining SHOTs of one episode in order after a single Director approval (V191).
 * Every SHOT is paid for at most once per approval. Any failure stops the sequence and waits for the Director.
 * It never generates voice, never retries paid work and never LOCKs by itself.
 */
@Service
public class RenderAllService {
    private static final Logger LOG = LoggerFactory.getLogger(RenderAllService.class);
    private static final int MAX_TOTAL_FRAMES = 180000;
    private final JdbcClient jdbc;
    private final AuthoredSceneRenderService scenes;
    private final MediaObjectStore objects;
    private final RenderAllTransition transition;
    private final Ep004DirectorSimpleFilmController film;
    private final TransactionTemplate tx;

    public RenderAllService(JdbcClient jdbc, AuthoredSceneRenderService scenes, MediaObjectStore objects,
            RenderAllTransition transition, Ep004DirectorSimpleFilmController film, PlatformTransactionManager transactions) {
        this.jdbc = jdbc; this.scenes = scenes; this.objects = objects; this.transition = transition; this.film = film;
        this.tx = new TransactionTemplate(transactions);
    }

    /** fixes: finished SHOTs the Director wants rendered again. maximumFrames: the whole approved cost. */
    public record StartRequest(UUID requestId, String expectedSourceCommit, List<String> fixes, Integer maximumFrames,
            Boolean confirmCpuRender) {}
    public record RunRequest(UUID runId) {}
    public record LockRequest(UUID runId, List<UUID> renderIds, Boolean confirmLock) {}
    public record Run(String id, String state, String issue, int maximumFrames) {}
    /**
     * state: LOCKED, READY, QUEUED, RENDERING, FAILED or WAITING. pending: the next approval has to render it.
     * fixable: a newer scene than the one in the finished MP4 is on the worker.
     */
    public record Shot(String shotKey, String title, String state, boolean pending, boolean fixable, String blocker,
            int durationInFrames, int progress, String error, String renderId, String videoUrl) {}
    public record State(boolean available, boolean ready, String sourceCommit, Run run, List<Shot> shots, List<String> blockers) {}

    private record Row(UUID id, String key, String title, int index, UUID locked, AuthoredSceneRenderService.Input voice,
            UUID active, String activeStatus, int progress, String error, UUID finished, String finishedCommit, int finishedFrames) {}
    private record OpenRun(UUID id, UUID packageId, UUID audit, String actor, String commit, String state, String issue, int maximum) {}
    private record Step(UUID shot, String key, int index, UUID take, boolean approved, UUID render, String status, String error,
            UUID locked, boolean own, boolean accepted) {}
    private record Comparison(UUID previous, UUID next, String shotKey) {}

    private static ResponseStatusException denied(String reason) { return new ResponseStatusException(HttpStatus.CONFLICT, reason); }

    private void requireOwner(UUID packageId) {
        var actor = DirectorIdentity.requireDirector();
        if (!jdbc.sql("select exists(select 1 from episode_package_import where id=:package and director_issuer=:issuer and director_subject=:subject and episode_key not in "
                + RetiredEpisodes.SQL_LIST + ")").param("package", packageId).param("issuer", actor.issuer()).param("subject", actor.subject()).query(Boolean.class).single())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Director-owned episode was not found.");
    }

    private Optional<OpenRun> open(UUID packageId) {
        return jdbc.sql("""
            select id,package_id,audit_id,actor_id,source_commit,state,issue,maximum_frames from render_all_run
            where package_id=:package and state in ('RUNNING','STOPPED','REVIEW')
            """).param("package", packageId).query((r, n) -> new OpenRun(r.getObject(1, UUID.class), r.getObject(2, UUID.class),
                r.getObject(3, UUID.class), r.getString(4), r.getString(5), r.getString(6), r.getString(7), r.getInt(8))).optional();
    }

    private OpenRun require(UUID packageId, UUID runId, String... states) {
        var run = open(packageId).orElse(null);
        if (run == null || !run.id().equals(runId) || !List.of(states).contains(run.state()))
            throw denied("Render all changed. Refresh before continuing.");
        return run;
    }

    /** The live worker commit that carries this episode's scenes, or null. */
    private String liveCommit(UUID packageId) {
        return jdbc.sql("""
            select c.source_commit from episode_factory_worker_capability c
            where exists(select 1 from episode_package_shot s join episode_package_import p on p.id=s.package_id
                where p.id=:package and c.bundled_scenes @> jsonb_build_array(p.episode_key||'-'||s.shot_key))
              and c.build_checked and c.universal_scene_build_checked and c.reviewed_baseline and c.reviewed_release_protocol
              and c.last_heartbeat_at>now()-interval '120 seconds'
            order by c.last_heartbeat_at desc limit 1
            """).param("package", packageId).query(String.class).optional().orElse(null);
    }

    private List<Row> rows(UUID packageId, String commit) {
        return jdbc.sql("""
            select s.id,s.shot_key,s.title,s.shot_index,l.render_id,
                   v.voice_take_id,v.narration,v.story,v.alignment,v.duration_seconds,
                   x.render_id,now_r.status,coalesce(now_r.progress,0),now_r.error,
                   done.id,done.source_commit,coalesce(done.frames,0)
            from episode_package_shot s
            left join episode_director_shot_lock l on l.package_id=s.package_id and l.shot_key=s.shot_key
            left join first_pass_shot_voice v on v.shot_id=s.id
            left join render_all_run o on o.package_id=s.package_id and o.state in ('RUNNING','STOPPED','REVIEW')
            left join render_all_shot x on x.run_id=o.id and x.shot_id=s.id
            left join remotion_render now_r on now_r.id=x.render_id
            -- The finished MP4 that still speaks the approved Take: the open run's own, else one of the live scene.
            left join lateral (
                select r.id,a.source_commit,coalesce(r.duration_in_frames,a.frames) frames
                from authored_scene_render_receipt a join remotion_render r on r.id=a.render_id and r.status='SUCCEEDED'
                where a.shot_id=s.id and a.voice_take_id=v.voice_take_id and a.input_manifest->>'scriptRevision'=v.revision::text
                  and a.input_manifest->>'sourceSha256'=v.source_sha256
                  and (a.render_id=x.render_id or a.source_commit=:commit)
                order by (a.render_id=x.render_id) desc nulls last,a.created_at desc,a.render_id desc limit 1
            ) done on true
            where s.package_id=:package order by s.shot_index
            """).param("package", packageId).param("commit", commit == null ? "" : commit).query((r, n) -> new Row(
                r.getObject(1, UUID.class), r.getString(2), r.getString(3), r.getInt(4), r.getObject(5, UUID.class),
                r.getObject(6) == null ? null : new AuthoredSceneRenderService.Input(r.getObject(6, UUID.class), r.getString(7),
                    r.getString(8), r.getString(9), r.getBigDecimal(10), r.getInt(4)),
                r.getObject(11, UUID.class), r.getString(12), r.getInt(13), r.getString(14),
                r.getObject(15, UUID.class), r.getString(16), r.getInt(17))).list();
    }

    private static String videoUrl(UUID render) { return "/api/v1/remotion/renders/" + render + "/video"; }

    private boolean broken(UUID previous, UUID next) {
        return previous != null && next != null && jdbc.sql("""
            select exists(select 1 from render_all_handoff where previous_render_id=:previous and render_id=:next and psnr<34)
            """).param("previous", previous).param("next", next).query(Boolean.class).single();
    }

    private Shot view(Row row, String commit, UUID previous) {
        if (row.locked() != null) return new Shot(row.key(), row.title(), "LOCKED", false, false, null,
            jdbc.sql("select coalesce(duration_in_frames,0) from remotion_render where id=:id").param("id", row.locked()).query(Integer.class).single(),
            100, null, row.locked().toString(), videoUrl(row.locked()));
        int frames = 0;
        String blocker = null;
        if (row.voice() == null) blocker = "VOICE_NOT_APPROVED";
        else try {
            frames = scenes.timeline(row.voice()).durationInFrames();
            if (frames > AuthoredSceneRenderService.MAX_FRAMES) blocker = "SHOT_TOO_LONG";
        } catch (IllegalArgumentException invalid) { blocker = "VOICE_CUES_NOT_VERIFIED"; }
        if (blocker == null && (commit == null || !commit.equals(scenes.workerCommit(row.id())))) blocker = "SCENE_NOT_ON_WORKER";
        boolean working = "QUEUED".equals(row.activeStatus()) || "RUNNING".equals(row.activeStatus());
        boolean ready = !working && row.finished() != null && !broken(previous, row.finished());
        String state = working ? "QUEUED".equals(row.activeStatus()) ? "QUEUED" : "RENDERING"
            : ready ? "READY" : row.active() != null && !"SUCCEEDED".equals(row.activeStatus()) ? "FAILED" : "WAITING";
        return new Shot(row.key(), row.title(), state, !ready && !working,
            ready && blocker == null && !commit.equals(row.finishedCommit()), blocker, ready ? row.finishedFrames() : frames,
            ready ? 100 : working ? row.progress() : 0, "FAILED".equals(state) ? row.error() : null,
            ready ? row.finished().toString() : null, ready ? videoUrl(row.finished()) : null);
    }

    private List<Shot> shots(List<Row> rows, String commit) {
        var out = new ArrayList<Shot>();
        UUID previous = null;
        for (Row row : rows) {
            out.add(view(row, commit, previous));
            previous = row.locked() != null ? row.locked() : row.finished();
        }
        return out;
    }

    @Transactional(readOnly = true)
    public State state(UUID packageId) {
        requireOwner(packageId);
        String commit = liveCommit(packageId);
        var shots = shots(rows(packageId, commit), commit);
        var run = open(packageId).orElse(null);
        // A voice or scene that is missing anywhere blocks the button: nothing may stop halfway for a known reason.
        var blockers = new LinkedHashSet<String>();
        for (Shot shot : shots) if (!"LOCKED".equals(shot.state()) && shot.blocker() != null
                && (shot.pending() || !"SCENE_NOT_ON_WORKER".equals(shot.blocker()))) blockers.add(shot.blocker());
        if (!objects.writable()) blockers.add("PRIVATE_VIDEO_STORAGE_NOT_WRITABLE");
        boolean running = run != null && "RUNNING".equals(run.state());
        boolean working = shots.stream().anyMatch(s -> "QUEUED".equals(s.state()) || "RENDERING".equals(s.state()));
        return new State(run != null || commit != null, !running && !working && blockers.isEmpty() && commit != null, commit,
            run == null ? null : new Run(run.id().toString(), run.state(), run.issue(), run.maximum()), shots, List.copyOf(blockers));
    }

    /** One audited approval for the exact remaining SHOTs. The cost can never exceed the approved number of frames. */
    @Transactional
    public State start(UUID packageId, StartRequest request, UUID audit) {
        requireOwner(packageId);
        var actor = DirectorIdentity.requireDirector();
        if (request == null || request.requestId() == null || !Boolean.TRUE.equals(request.confirmCpuRender()) || audit == null
                || request.maximumFrames() == null || request.maximumFrames() < 2 || request.maximumFrames() > MAX_TOTAL_FRAMES)
            throw denied("Explicit bounded Director CPU approval is required.");
        jdbc.sql("select pg_advisory_xact_lock(172031)").query((r, n) -> true).single();
        // A repeated click or a lost response returns the original approval instead of a second one.
        if (jdbc.sql("select exists(select 1 from render_all_run where request_id=:request and package_id=:package)")
                .param("request", request.requestId()).param("package", packageId).query(Boolean.class).single()) return state(packageId);
        State before = state(packageId);
        if (!before.ready()) throw denied("Not ready to render: " + String.join(", ", before.blockers()));
        if (!before.sourceCommit().equals(request.expectedSourceCommit())) throw denied("The scenes changed. Refresh before approving.");
        var fixes = new HashSet<>(request.fixes() == null ? List.<String>of() : request.fixes());
        var approved = new HashSet<String>();
        for (Shot shot : before.shots()) {
            if (fixes.remove(shot.shotKey())) {
                if (!shot.fixable()) throw denied("The corrected " + shot.shotKey() + " scene is not on the render worker yet.");
                approved.add(shot.shotKey());
            } else if (shot.pending()) approved.add(shot.shotKey());
        }
        if (!fixes.isEmpty() || approved.isEmpty()) throw denied("There is nothing to render in this selection.");
        int total = 0;
        boolean afterApproved = false;
        var may = new HashSet<>(approved);
        for (Shot shot : before.shots()) {
            boolean own = approved.contains(shot.shotKey());
            // The finished SHOT after a corrected one is rendered again only if its first frame no longer matches.
            if (!own && afterApproved && shot.blocker() == null && !"LOCKED".equals(shot.state())) may.add(shot.shotKey());
            if (may.contains(shot.shotKey())) total = Math.addExact(total, shot.durationInFrames());
            afterApproved = own;
        }
        if (total > request.maximumFrames() || total > MAX_TOTAL_FRAMES) throw denied("The approved length changed. Refresh before approving.");
        var rows = rows(packageId, before.sourceCommit());
        jdbc.sql("update render_all_run set state='CLOSED',updated_at=now() where package_id=:package and state in ('STOPPED','REVIEW')")
            .param("package", packageId).update();
        UUID run = UUID.randomUUID();
        jdbc.sql("""
            insert into render_all_run(id,package_id,request_id,audit_id,actor_id,actor_issuer,actor_subject,source_commit,maximum_frames)
            values(:id,:package,:request,:audit,:actor,:issuer,:subject,:commit,:maximum)
            """).param("id", run).param("package", packageId).param("request", request.requestId()).param("audit", audit)
            .param("actor", actor.auditName()).param("issuer", actor.issuer()).param("subject", actor.subject())
            .param("commit", before.sourceCommit()).param("maximum", total).update();
        for (Row row : rows) if (row.locked() == null) jdbc.sql("""
            insert into render_all_shot(run_id,shot_id,voice_take_id,approved,render_id) values(:run,:shot,:take,:approved,cast(:render as uuid))
            """).param("run", run).param("shot", row.id()).param("take", row.voice().take()).param("approved", may.contains(row.key()))
            .param("render", approved.contains(row.key()) ? null : row.finished(), java.sql.Types.OTHER).update();
        LOG.info("Render all APPROVED packageId={} shots={} maximumFrames={}", packageId, approved.size(), total);
        return state(packageId);
    }

    /** No further SHOT starts. A SHOT that is already rendering finishes, because its CPU is already spent. */
    @Transactional
    public State stop(UUID packageId, RunRequest request) {
        requireOwner(packageId);
        jdbc.sql("select pg_advisory_xact_lock(172031)").query((r, n) -> true).single();
        var run = require(packageId, request == null ? null : request.runId(), "RUNNING");
        move(run.id(), "STOPPED", "Stopped by the Director.");
        return state(packageId);
    }

    /** Leaves Render all without locking anything. The finished MP4s stay in storage. */
    @Transactional
    public State close(UUID packageId, RunRequest request) {
        requireOwner(packageId);
        jdbc.sql("select pg_advisory_xact_lock(172031)").query((r, n) -> true).single();
        var run = require(packageId, request == null ? null : request.runId(), "STOPPED", "REVIEW");
        if (state(packageId).shots().stream().anyMatch(s -> "QUEUED".equals(s.state()) || "RENDERING".equals(s.state())))
            throw denied("The current SHOT is still finishing.");
        move(run.id(), "CLOSED", run.issue());
        return state(packageId);
    }

    /** The Director's one LOCK: exactly the MP4s on the review screen, in SHOT order, then the lossless join. */
    @Transactional
    public State lock(UUID packageId, LockRequest request, UUID audit) {
        requireOwner(packageId);
        if (request == null || request.renderIds() == null || !Boolean.TRUE.equals(request.confirmLock()) || audit == null)
            throw denied("Explicit Director LOCK approval is required.");
        String action = ("POST_" + ("/api/v1/episode-packages/" + packageId + "/render-all/lock").replaceAll("[^A-Za-z0-9]+", "_"))
            .toUpperCase(Locale.ROOT);
        if (!jdbc.sql("select exists(select 1 from production_preflight_audit where id=:audit and passed and action_key=:action)")
                .param("audit", audit).param("action", action).query(Boolean.class).single()) throw denied("Exact audited LOCK required.");
        jdbc.sql("select pg_advisory_xact_lock(172031)").query((r, n) -> true).single();
        var run = require(packageId, request.runId(), "REVIEW");
        var steps = steps(run);
        if (!steps.stream().allMatch(Step::accepted)) throw denied("A script, voice or video changed after the render. Refresh before locking.");
        if (!steps.stream().map(s -> s.locked() != null ? s.locked() : s.render()).toList().equals(request.renderIds()))
            throw denied("These are not the videos on the review screen. Refresh before locking.");
        for (Step step : steps) if (step.locked() == null) {
            var video = video(step.render());
            objects.verifyVideoManifest(video.key(), video.sha256(), video.bytes());
            jdbc.sql("insert into episode_director_shot_lock(package_id,shot_key,render_id) values(:package,:shot,:render)")
                .param("package", packageId).param("shot", step.key()).param("render", step.render()).update();
        }
        move(run.id(), "LOCKED", null);
        LOG.info("Render all LOCKED by the Director packageId={} shots={}", packageId, steps.size());
        int frames = jdbc.sql("select frames from universal_first_pass_assembly_inputs where package_id=:package")
            .param("package", packageId).query(Integer.class).optional().orElse(0);
        boolean free = !scenes.productionBusy() && objects.writable() && jdbc.sql("""
            select not exists(select 1 from episode_director_film_job where status in ('QUEUED','RUNNING') or package_id=:package)
            """).param("package", packageId).query(Boolean.class).single();
        // When another job is active the LOCKs stand and "Assemble Full Video" stays available.
        if (frames > 0 && frames <= MAX_TOTAL_FRAMES && free) film.assembleFirstPass(packageId, frames, audit);
        return state(packageId);
    }

    private void move(UUID run, String state, String issue) {
        jdbc.sql("update render_all_run set state=:state,issue=:issue,updated_at=now() where id=:run").param("state", state)
            .param("issue", issue == null ? null : issue.substring(0, Math.min(500, issue.length()))).param("run", run).update();
    }

    private RenderAllTransition.Video video(UUID render) {
        return jdbc.sql("select video_object_key,video_sha256,video_object_bytes from remotion_render where id=:id and status='SUCCEEDED'")
            .param("id", render).query((r, n) -> new RenderAllTransition.Video(r.getString(1), r.getString(2), r.getLong(3))).optional()
            .orElseThrow(() -> denied("A finished SHOT MP4 is missing."));
    }

    /** accepted: the same database contract that the canonical LOCK requires. */
    private List<Step> steps(OpenRun run) {
        return jdbc.sql("""
            select s.id,s.shot_key,s.shot_index,x.voice_take_id,coalesce(x.approved,false),x.render_id,r.status,r.error,l.render_id,
                   exists(select 1 from authored_scene_render_receipt a where a.render_id=x.render_id and a.run_id=x.run_id),
                   l.render_id is not null or exists(select 1 from universal_scene_first_pass_visual_lock_candidate c
                       where c.package_id=s.package_id and c.shot_key=s.shot_key and c.render_id=x.render_id and c.actor_id=:actor)
            from episode_package_shot s
            left join render_all_shot x on x.shot_id=s.id and x.run_id=:run
            left join remotion_render r on r.id=x.render_id
            left join episode_director_shot_lock l on l.package_id=s.package_id and l.shot_key=s.shot_key
            where s.package_id=:package order by s.shot_index
            """).param("run", run.id()).param("package", run.packageId()).param("actor", run.actor()).query((r, n) -> new Step(
                r.getObject(1, UUID.class), r.getString(2), r.getInt(3), r.getObject(4, UUID.class), r.getBoolean(5),
                r.getObject(6, UUID.class), r.getString(7), r.getString(8), r.getObject(9, UUID.class), r.getBoolean(10),
                r.getBoolean(11))).list();
    }

    @Scheduled(initialDelayString = "${MEDIAOS_RENDER_ALL_START_DELAY_MS:20000}", fixedDelayString = "${MEDIAOS_RENDER_ALL_POLL_MS:5000}")
    public void advance() {
        try {
            for (UUID run : jdbc.sql("select id from render_all_run where state='RUNNING' order by created_at").query(UUID.class).list())
                advance(run);
        } catch (RuntimeException unavailable) {
            LOG.warn("Render all could not read its queue; nothing was started: {}", unavailable.getMessage());
        }
    }

    /** Two minutes of consecutive failures at the normal pace. Then the Director is told instead of waiting for ever. */
    static final int MAX_TEMPORARY_FAILURES = 24;
    private final java.util.Map<UUID, Integer> temporaryFailures = new java.util.concurrent.ConcurrentHashMap<>();

    void advance(UUID run) {
        try {
            Comparison comparison = tx.execute(status -> next(run));
            temporaryFailures.remove(run);
            if (comparison == null) return;
            BigDecimal psnr;
            var previous = video(comparison.previous()); var next = video(comparison.next());
            try { psnr = transition.psnr(previous, next); }
            catch (java.io.IOException failed) {
                LOG.warn("Render all could not compare the transition into {}", comparison.shotKey(), failed);
                stop(run, "The transition into " + comparison.shotKey() + " could not be checked.");
                return;
            }
            jdbc.sql("""
                insert into render_all_handoff(previous_render_id,render_id,previous_sha256,video_sha256,psnr)
                values(:previous,:next,:previousSha,:nextSha,:psnr) on conflict do nothing
                """).param("previous", comparison.previous()).param("next", comparison.next())
                .param("previousSha", previous.sha256()).param("nextSha", next.sha256()).param("psnr", psnr).update();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (ResponseStatusException | DataIntegrityViolationException refused) {
            // The transaction rolled back, so no job was queued. Waiting for the Director is always safe.
            LOG.warn("Render all stopped runId={}", run, refused);
            stop(run, refused instanceof StorageHealthService.StorageLimitException ? "Storage is almost full. No SHOT was started."
                : "The next SHOT could not be started: " + (refused instanceof ResponseStatusException r && r.getReason() != null
                    ? r.getReason() : "its approved inputs changed."));
        } catch (RuntimeException temporary) {
            int failures = temporaryFailures.merge(run, 1, Integer::sum);
            LOG.warn("Render all will try again runId={} failures={}", run, failures, temporary);
            if (failures < MAX_TEMPORARY_FAILURES) return;
            temporaryFailures.remove(run);
            stop(run, "MediaOS could not prepare the next SHOT. Nothing was started. Continue to try again.");
        }
    }

    private void stop(UUID run, String issue) {
        tx.executeWithoutResult(status -> jdbc.sql("""
            update render_all_run set state='STOPPED',issue=:issue,updated_at=now() where id=:run and state='RUNNING'
            """).param("issue", issue.substring(0, Math.min(500, issue.length()))).param("run", run).update());
    }

    /** One decision under the production lock. Returns a frame comparison to make outside the transaction. */
    private Comparison next(UUID id) {
        jdbc.sql("select pg_advisory_xact_lock(172031)").query((r, n) -> true).single();
        var run = jdbc.sql("select package_id from render_all_run where id=:id and state='RUNNING'").param("id", id)
            .query(UUID.class).optional().flatMap(this::open).orElse(null);
        if (run == null || !run.id().equals(id)) return null;
        // The usual tick: one SHOT is on the worker. Nothing else has to be verified until it ends.
        if (jdbc.sql("""
            select exists(select 1 from render_all_shot x join remotion_render r on r.id=x.render_id
                where x.run_id=:run and r.status in ('QUEUED','RUNNING'))
            """).param("run", id).query(Boolean.class).single()) return null;
        UUID previous = null;
        for (Step step : steps(run)) {
            if (step.locked() != null) { previous = step.locked(); continue; }
            if (step.take() == null) { move(id, "STOPPED", step.key() + " is not part of this approval."); return null; }
            if (step.render() == null) { start(run, step); return null; }
            if ("QUEUED".equals(step.status()) || "RUNNING".equals(step.status())) return null;
            if (!"SUCCEEDED".equals(step.status())) {
                move(id, "STOPPED", step.key() + " failed: " + (step.error() == null ? "unknown reason" : step.error()));
                return null;
            }
            if (step.accepted()) { previous = step.render(); continue; }
            if (step.own() || previous == null) { move(id, "STOPPED", "The script, voice or video of " + step.key() + " changed."); return null; }
            var psnr = jdbc.sql("select psnr from render_all_handoff where previous_render_id=:previous and render_id=:next")
                .param("previous", previous).param("next", step.render()).query(BigDecimal.class).optional();
            if (psnr.isEmpty()) return new Comparison(previous, step.render(), step.key());
            if (psnr.get().compareTo(RenderAllTransition.MINIMUM) >= 0) {
                move(id, "STOPPED", "The script, voice or video of " + step.key() + " changed."); return null;
            }
            if (!step.approved()) {
                move(id, "STOPPED", step.key() + " no longer starts from the last frame of the SHOT before it and has to be rendered again.");
                return null;
            }
            jdbc.sql("update render_all_shot set render_id=null where run_id=:run and shot_id=:shot").param("run", id).param("shot", step.shot()).update();
            start(run, step); return null;
        }
        move(id, "REVIEW", null);
        LOG.info("Render all READY FOR REVIEW packageId={}", run.packageId());
        return null;
    }

    private void start(OpenRun run, Step step) {
        if (!step.approved()) { move(run.id(), "STOPPED", step.key() + " is not part of this approval."); return; }
        var plan = scenes.plan(step.shot(), run.actor());
        if (plan.commit() == null || scenes.productionBusy()) return; // The worker restarts or serves another job: wait, nothing is lost.
        String issue = !plan.commit().equals(run.commit()) ? "The scenes on the render worker changed."
            : plan.input() != null && !plan.input().take().equals(step.take()) ? "The approved voice of " + step.key() + " changed."
            : !plan.blockers().isEmpty() ? step.key() + " is not ready: " + String.join(", ", plan.blockers()) : null;
        if (issue != null) { move(run.id(), "STOPPED", issue); return; }
        UUID request = UUID.nameUUIDFromBytes(("RENDER_ALL\n" + run.id() + "\n" + step.shot()).getBytes(StandardCharsets.UTF_8));
        UUID render = scenes.insert(step.shot(), run.actor(), request, run.audit(), run.id(), run.commit(), plan.cues(), plan.frames(), plan.frames());
        jdbc.sql("update render_all_shot set render_id=:render where run_id=:run and shot_id=:shot")
            .param("render", render).param("run", run.id()).param("shot", step.shot()).update();
        LOG.info("Render all queued {} renderId={} packageId={}", step.key(), render, run.packageId());
    }
}
