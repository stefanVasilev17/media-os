package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.system.RetiredEpisodes;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Pattern;

/**
 * Generates the missing voices of one episode in order after a single Director approval (V192), then lets the
 * Director approve the whole set at once. Every SHOT is paid for at most once per approval. Any failure stops the
 * sequence and waits for the Director. It never retries a paid request and never approves a voice by itself.
 */
@Service
public class VoiceAllService {
    private static final Logger LOG = LoggerFactory.getLogger(VoiceAllService.class);
    private static final int MAX_CHARACTERS = 60000;
    /** One minute of consecutive failures before anything was sent. Then the Director is told. */
    static final int MAX_TEMPORARY_FAILURES = 12;
    /** Warnings that make a Take unusable. The others are advice and the Director decides. */
    private static final Set<String> UNUSABLE = Set.of("CUES_NOT_FOUND", "DAMAGED", "SILENT");
    private static final Pattern PROVIDER_REASON = Pattern.compile("\"status\"\\s*:\\s*\"([a-z_]{1,60})\"");

    private final JdbcClient jdbc;
    private final EpisodePackageVoiceStudioService voices;
    private final EpisodePackageCueTimingVerifier timing;
    private final TransactionTemplate tx;
    // ElevenLabs answers in seconds or minutes, so paid calls never occupy the shared scheduler thread.
    private final ExecutorService worker = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("voice-all").factory());
    private final Set<UUID> working = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Integer> temporaryFailures = new ConcurrentHashMap<>();

    public VoiceAllService(JdbcClient jdbc, EpisodePackageVoiceStudioService voices, EpisodePackageCueTimingVerifier timing,
            PlatformTransactionManager transactions) {
        this.jdbc = jdbc; this.voices = voices; this.timing = timing; this.tx = new TransactionTemplate(transactions);
    }

    /** fixes: SHOTs whose voice the Director wants once more. maximumCharacters: the whole approved cost. */
    public record StartRequest(UUID requestId, List<String> fixes, Integer maximumCharacters, Boolean confirmPaidElevenLabs) {}
    public record RunRequest(UUID runId) {}
    public record Choice(String shotKey, UUID takeId) {}
    public record ApproveRequest(List<Choice> voices, Boolean confirmApproval) {}
    public record Run(String id, String state, String issue, int maximumCharacters) {}
    /** warnings: CUES_NOT_FOUND, DAMAGED, SILENT, LONG_PAUSE, ABRUPT_END, FAST or SLOW. usable: may be approved. */
    public record Take(String id, int number, BigDecimal seconds, List<String> warnings, boolean usable) {}
    /**
     * state: LOCKED, APPROVED, READY (waits for the Director's ear), GENERATING, WAITING or MISSING.
     * characters: what one new Take sends to ElevenLabs, 0 when it cannot be generated; blocker says why.
     */
    public record Shot(String shotKey, String title, String state, String narration, int characters, String blocker,
            List<Take> takes, String takeId) {}
    public record State(Run run, List<Shot> shots) {}

    private record Row(UUID id, String key, String title, boolean locked, int revision, String narration, String story,
            UUID chosen, OffsetDateTime chosenAt, boolean unresolved, String requestStatus, boolean queued) {}
    private record StoredTake(UUID shot, Take take, OffsetDateTime at) {}
    private record OpenRun(UUID id, UUID packageId, DirectorIdentity.Actor actor, String state) {}
    private record Step(UUID shot, String key, int revision, String hash, UUID request, String status, boolean stale) {}

    private static ResponseStatusException denied(String reason) { return new ResponseStatusException(HttpStatus.CONFLICT, reason); }

    private void requireOwner(UUID packageId) {
        var actor = DirectorIdentity.requireDirector();
        if (!jdbc.sql("select exists(select 1 from episode_package_import where id=:package and director_issuer=:issuer and director_subject=:subject and episode_key not in "
                + RetiredEpisodes.SQL_LIST + ")").param("package", packageId).param("issuer", actor.issuer()).param("subject", actor.subject()).query(Boolean.class).single())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Director-owned episode was not found.");
    }

    private Run latest(UUID packageId) {
        return jdbc.sql("select id,state,issue,maximum_characters from voice_all_run where package_id=:package order by created_at desc,id limit 1")
            .param("package", packageId).query((r, n) -> new Run(r.getString(1), r.getString(2), r.getString(3), r.getInt(4))).optional().orElse(null);
    }

    private List<Row> rows(UUID packageId) {
        return jdbc.sql("""
            select s.id,s.shot_key,s.title,
                   exists(select 1 from episode_director_shot_lock l where l.package_id=s.package_id and l.shot_key=s.shot_key),
                   rev.revision,rev.narration,s.original_visual_story::text,chosen.take_id,chosen.selected_at,
                   exists(select 1 from episode_package_voice_request q where q.shot_id=s.id and q.status in ('IN_FLIGHT','UNCERTAIN')),
                   q.status,x.shot_id is not null
            from episode_package_shot s
            join lateral (select * from episode_package_shot_revision r where r.shot_id=s.id order by r.revision desc limit 1) rev on true
            left join lateral (select c.take_id,c.selected_at from episode_package_voice_choice c
                join episode_package_voice_take t on t.id=c.take_id and t.shot_id=s.id and t.revision=rev.revision
                where c.shot_id=s.id and c.revision=rev.revision order by c.selected_at desc,c.id desc limit 1) chosen on true
            left join voice_all_run o on o.package_id=s.package_id and o.state='RUNNING'
            left join voice_all_shot x on x.run_id=o.id and x.shot_id=s.id
            left join episode_package_voice_request q on q.request_id=x.voice_request_id
            where s.package_id=:package order by s.shot_index
            """).param("package", packageId).query((r, n) -> new Row(r.getObject(1, UUID.class), r.getString(2), r.getString(3),
                r.getBoolean(4), r.getInt(5), r.getString(6), r.getString(7), r.getObject(8, UUID.class),
                r.getObject(9, OffsetDateTime.class), r.getBoolean(10), r.getString(11), r.getBoolean(12))).list();
    }

    /** Every Take of the current texts, oldest first. */
    private Map<UUID, List<StoredTake>> takes(UUID packageId, List<Row> rows) {
        var byShot = new HashMap<UUID, Row>();
        for (Row row : rows) byShot.put(row.id(), row);
        var out = new HashMap<UUID, List<StoredTake>>();
        jdbc.sql("""
            select t.shot_id,t.id,t.take_number,t.duration_seconds,t.generated_alignment::text,t.generated_at,c.warnings
            from episode_package_voice_take t join episode_package_shot s on s.id=t.shot_id
            left join episode_package_voice_sound_check c on c.take_id=t.id
            where s.package_id=:package and t.revision=(select max(r.revision) from episode_package_shot_revision r where r.shot_id=s.id)
            order by t.take_number
            """).param("package", packageId).query((r, n) -> {
                Row row = byShot.get(r.getObject(1, UUID.class));
                var warnings = new ArrayList<String>();
                BigDecimal seconds = r.getBigDecimal(4);
                if (!timing.verify(row.narration(), row.story(), r.getString(5), seconds).verified()) warnings.add("CUES_NOT_FOUND");
                if (r.getString(7) != null) for (String warning : r.getString(7).split(",")) if (!warning.isBlank()) warnings.add(warning);
                String pace = pace(row.narration(), seconds);
                if (pace != null) warnings.add(pace);
                return new StoredTake(row.id(), new Take(r.getString(2), r.getInt(3), seconds, List.copyOf(warnings),
                    Collections.disjoint(warnings, UNUSABLE)), r.getObject(6, OffsetDateTime.class));
            }).list().forEach(take -> out.computeIfAbsent(take.shot(), key -> new ArrayList<>()).add(take));
        return out;
    }

    /** A calm documentary reading is about 110 to 160 words per minute, pauses included. */
    static String pace(String narration, BigDecimal seconds) {
        if (narration == null || seconds == null || seconds.signum() <= 0) return null;
        double words = narration.trim().split("\\s+").length * 60 / seconds.doubleValue();
        return words > 185 ? "FAST" : words < 80 ? "SLOW" : null;
    }

    private Shot view(UUID packageId, Row row, List<StoredTake> takes) {
        if (row.locked()) return new Shot(row.key(), row.title(), "LOCKED", row.narration(), 0, null, List.of(),
            row.chosen() == null ? null : row.chosen().toString());
        int characters = 0;
        String blocker = null;
        if (row.unresolved()) blocker = row.queued() ? null : "ElevenLabs did not confirm the last request, so it is not sent again. Check it in ElevenLabs.";
        else {
            var studio = voices.state(packageId, row.key());
            if (studio.canGenerateSlow()) characters = voices.slowCharacters(row.narration());
            else blocker = studio.blockedReason().isBlank() ? "This text cannot be read with the slow natural voice." : studio.blockedReason();
        }
        StoredTake newest = takes.isEmpty() ? null : takes.getLast();
        boolean fresh = newest != null && (row.chosen() == null || newest.at().isAfter(row.chosenAt()));
        boolean generating = row.queued() && "IN_FLIGHT".equals(row.requestStatus());
        boolean waiting = row.queued() && row.requestStatus() == null;
        String state = generating ? "GENERATING" : waiting ? "WAITING" : fresh ? "READY" : row.chosen() != null ? "APPROVED" : "MISSING";
        return new Shot(row.key(), row.title(), state, row.narration(), characters, blocker, takes.stream().map(StoredTake::take).toList(),
            fresh ? newest.take().id() : row.chosen() == null ? null : row.chosen().toString());
    }

    @Transactional(readOnly = true)
    public State state(UUID packageId) {
        requireOwner(packageId);
        var rows = rows(packageId);
        var takes = takes(packageId, rows);
        return new State(latest(packageId), rows.stream().map(row -> view(packageId, row, takes.getOrDefault(row.id(), List.of()))).toList());
    }

    private void requireNoRender(UUID packageId) {
        if (jdbc.sql("select exists(select 1 from render_all_run where package_id=:package and state='RUNNING')")
                .param("package", packageId).query(Boolean.class).single())
            throw denied("The film is being rendered. Voices can change after it.");
    }

    /** One audited approval for the exact missing SHOTs and texts. The cost can never exceed the approved characters. */
    @Transactional
    public State start(UUID packageId, StartRequest request, UUID audit) {
        requireOwner(packageId);
        var actor = DirectorIdentity.requireDirector();
        if (request == null || request.requestId() == null || !Boolean.TRUE.equals(request.confirmPaidElevenLabs()) || audit == null
                || request.maximumCharacters() == null || request.maximumCharacters() < 20 || request.maximumCharacters() > MAX_CHARACTERS)
            throw denied("Explicit bounded Director voice approval is required.");
        jdbc.sql("select pg_advisory_xact_lock(172031)").query((r, n) -> true).single();
        // A repeated click or a lost response returns the original approval instead of a second one.
        if (jdbc.sql("select exists(select 1 from voice_all_run where request_id=:request and package_id=:package)")
                .param("request", request.requestId()).param("package", packageId).query(Boolean.class).single()) return state(packageId);
        State before = state(packageId);
        if (before.run() != null && "RUNNING".equals(before.run().state())) throw denied("The voices are already being generated.");
        requireNoRender(packageId);
        var fixes = new HashSet<>(request.fixes() == null ? List.<String>of() : request.fixes());
        var approved = new LinkedHashMap<String, Shot>();
        int total = 0;
        for (Shot shot : before.shots()) {
            boolean again = fixes.remove(shot.shotKey());
            if (again && (shot.characters() == 0 || "LOCKED".equals(shot.state())))
                throw denied(shot.shotKey() + " cannot get a new voice. " + (shot.blocker() == null ? "" : shot.blocker()));
            if (!again && !("MISSING".equals(shot.state()) && shot.characters() > 0)) continue;
            approved.put(shot.shotKey(), shot);
            total = Math.addExact(total, shot.characters());
        }
        if (!fixes.isEmpty() || approved.isEmpty()) throw denied("There is no voice to generate in this selection.");
        if (total > request.maximumCharacters() || total > MAX_CHARACTERS) throw denied("The approved text changed. Refresh before approving.");
        UUID run = UUID.randomUUID();
        jdbc.sql("""
            insert into voice_all_run(id,package_id,request_id,audit_id,actor_issuer,actor_subject,actor_id,maximum_characters)
            values(:id,:package,:request,:audit,:issuer,:subject,:actor,:maximum)
            """).param("id", run).param("package", packageId).param("request", request.requestId()).param("audit", audit)
            .param("issuer", actor.issuer()).param("subject", actor.subject()).param("actor", actor.auditName()).param("maximum", total).update();
        for (Row row : rows(packageId)) if (approved.containsKey(row.key())) jdbc.sql("""
            insert into voice_all_shot(run_id,shot_id,revision,narration_sha256,characters,voice_request_id)
            values(:run,:shot,:revision,:hash,:characters,:request)
            """).param("run", run).param("shot", row.id()).param("revision", row.revision())
            .param("hash", EpisodePackageValidator.sha256(row.narration())).param("characters", approved.get(row.key()).characters())
            .param("request", UUID.nameUUIDFromBytes(("VOICE_ALL\n" + run + "\n" + row.id()).getBytes(StandardCharsets.UTF_8))).update();
        LOG.info("Voice all APPROVED packageId={} shots={} maximumCharacters={}", packageId, approved.size(), total);
        return state(packageId);
    }

    /** No further SHOT starts. A voice that is already being generated finishes, because it is already paid. */
    @Transactional
    public State stop(UUID packageId, RunRequest request) {
        requireOwner(packageId);
        if (request == null || request.runId() == null || jdbc.sql("""
                update voice_all_run set state='STOPPED',issue='Stopped by the Director.',updated_at=now()
                where id=:run and package_id=:package and state='RUNNING'
                """).param("run", request.runId()).param("package", packageId).update() != 1)
            throw denied("The voices changed. Refresh before continuing.");
        return state(packageId);
    }

    /** The Director's one approval: exactly the Takes on the screen, for every SHOT that is not locked. */
    public State approve(UUID packageId, ApproveRequest request, UUID audit) {
        requireOwner(packageId);
        var actor = DirectorIdentity.requireDirector();
        if (request == null || request.voices() == null || !Boolean.TRUE.equals(request.confirmApproval()) || audit == null)
            throw denied("Explicit Director voice approval is required.");
        String action = ("POST_" + ("/api/v1/episode-packages/" + packageId + "/voice-all/approve").replaceAll("[^A-Za-z0-9]+", "_"))
            .toUpperCase(Locale.ROOT);
        if (!jdbc.sql("select exists(select 1 from production_preflight_audit where id=:audit and passed and action_key=:action)")
                .param("audit", audit).param("action", action).query(Boolean.class).single()) throw denied("Exact audited approval required.");
        var wanted = new LinkedHashMap<String, UUID>();
        for (Choice choice : request.voices()) if (choice == null || choice.shotKey() == null || choice.takeId() == null
            || wanted.put(choice.shotKey(), choice.takeId()) != null) throw denied("One voice for every SHOT is required.");
        var chosen = choices(packageId, wanted);
        // The actual sound is read back and verified before anything is approved.
        for (String key : chosen) voices.audio(packageId, key, wanted.get(key));
        tx.executeWithoutResult(status -> {
            jdbc.sql("select pg_advisory_xact_lock(172031)").query((r, n) -> true).single();
            jdbc.sql("select id from episode_package_shot where package_id=:package order by shot_index for update").param("package", packageId)
                .query(UUID.class).list();
            requireNoRender(packageId);
            if (!choices(packageId, wanted).equals(chosen)) throw denied("A text or voice changed. Refresh before approving.");
            for (Row row : rows(packageId)) if (chosen.contains(row.key())) jdbc.sql("""
                insert into episode_package_voice_choice(id,shot_id,revision,take_id,actor_issuer,actor_subject,selected_at)
                values(:id,:shot,:revision,:take,:issuer,:subject,clock_timestamp())
                """).param("id", UUID.randomUUID()).param("shot", row.id()).param("revision", row.revision())
                .param("take", wanted.get(row.key())).param("issuer", actor.issuer()).param("subject", actor.subject()).update();
        });
        LOG.info("Voices APPROVED by the Director packageId={} shots={} auditId={}", packageId, chosen.size(), audit);
        return state(packageId);
    }

    /** The SHOTs this approval changes, after checking that it names one usable current Take for every open SHOT. */
    private List<String> choices(UUID packageId, Map<String, UUID> wanted) {
        State now = state(packageId);
        if (now.run() != null && "RUNNING".equals(now.run().state())) throw denied("The voices are still being generated.");
        var open = now.shots().stream().filter(shot -> !"LOCKED".equals(shot.state())).toList();
        if (!new HashSet<>(open.stream().map(Shot::shotKey).toList()).equals(wanted.keySet())) throw denied("One voice for every SHOT is required.");
        var out = new ArrayList<String>();
        for (Shot shot : open) {
            String take = wanted.get(shot.shotKey()).toString();
            var stored = shot.takes().stream().filter(t -> t.id().equals(take)).findFirst()
                .orElseThrow(() -> denied("The voice of " + shot.shotKey() + " changed. Refresh before approving."));
            if (!stored.usable()) throw denied("The voice of " + shot.shotKey() + " cannot be used. Generate it again.");
            if (!"APPROVED".equals(shot.state()) || !take.equals(shot.takeId())) out.add(shot.shotKey());
        }
        if (out.isEmpty()) throw denied("These voices are already approved.");
        return out;
    }

    @Scheduled(initialDelayString = "${MEDIAOS_VOICE_ALL_START_DELAY_MS:20000}", fixedDelayString = "${MEDIAOS_VOICE_ALL_POLL_MS:5000}")
    public void advance() {
        try {
            for (UUID run : jdbc.sql("select id from voice_all_run where state='RUNNING' order by created_at").query(UUID.class).list())
                if (working.add(run)) worker.execute(() -> { try { process(run); } finally { working.remove(run); } });
        } catch (RejectedExecutionException closing) {
            LOG.info("The server is stopping; no new voice was started.");
        } catch (RuntimeException unavailable) {
            LOG.warn("Voice all could not read its queue; nothing was started: {}", unavailable.getMessage());
        }
    }

    /** A paid answer that is already on its way is saved before the server stops. */
    @PreDestroy
    void close() {
        worker.shutdown();
        try { if (!worker.awaitTermination(25, TimeUnit.SECONDS)) LOG.warn("A voice request did not finish before the server stopped."); }
        catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
    }

    /** Runs until the sequence ends, stops or has to wait. Package-private so tests can drive it. */
    void process(UUID id) {
        try {
            while (!worker.isShutdown() && step(id)) temporaryFailures.remove(id);
        } catch (RuntimeException temporary) {
            // Nothing was sent in this round: a sent request always leaves a status that step() reads first.
            int failures = temporaryFailures.merge(id, 1, Integer::sum);
            LOG.warn("Voice all will try again runId={} failures={}", id, failures, temporary);
            if (failures < MAX_TEMPORARY_FAILURES) return;
            temporaryFailures.remove(id);
            try { finish(id, "STOPPED", "MediaOS could not prepare the next voice. Nothing was sent. Continue to try again."); }
            catch (RuntimeException unavailable) { LOG.warn("Voice all could not be stopped runId={}", id, unavailable); }
        }
    }

    /** One SHOT. True when the next one may follow immediately. */
    private boolean step(UUID id) {
        var run = jdbc.sql("select id,package_id,actor_issuer,actor_subject,actor_id,state from voice_all_run where id=:id").param("id", id)
            .query((r, n) -> new OpenRun(r.getObject(1, UUID.class), r.getObject(2, UUID.class),
                new DirectorIdentity.Actor(r.getString(3), r.getString(4), r.getString(5)), r.getString(6))).single();
        if (!"RUNNING".equals(run.state())) return false;
        var step = jdbc.sql("""
            select s.id,s.shot_key,x.revision,x.narration_sha256,x.voice_request_id,q.status,coalesce(q.started_at<now()-interval '6 minutes',false)
            from voice_all_shot x join episode_package_shot s on s.id=x.shot_id
            left join episode_package_voice_request q on q.request_id=x.voice_request_id
            where x.run_id=:run and q.status is distinct from 'COMPLETED' order by s.shot_index limit 1
            """).param("run", id).query((r, n) -> new Step(r.getObject(1, UUID.class), r.getString(2), r.getInt(3), r.getString(4),
                r.getObject(5, UUID.class), r.getString(6), r.getBoolean(7))).optional().orElse(null);
        if (step == null) {
            finish(id, "FINISHED", null);
            LOG.info("Voice all READY TO HEAR packageId={}", run.packageId());
            return false;
        }
        if (step.status() != null) {
            // Another instance may still be receiving this answer while a new version of MediaOS starts.
            if ("IN_FLIGHT".equals(step.status()) && !step.stale()) return false;
            finish(id, "STOPPED", "REJECTED".equals(step.status()) ? "ElevenLabs refused " + step.key() + ". No voice was made."
                : "ElevenLabs did not confirm " + step.key() + ". It may already be charged, so it is not sent again.");
            return false;
        }
        try {
            voices.generateApproved(run.actor(), run.packageId(), step.key(), step.revision(), step.hash(), step.request(), "SLOW_NATURAL",
                () -> admit(id, step));
            LOG.info("Voice all generated {} packageId={}", step.key(), run.packageId());
            return true;
        } catch (RuntimeException failure) {
            String status = jdbc.sql("select status from episode_package_voice_request where request_id=:request")
                .param("request", step.request()).query(String.class).optional().orElse(null);
            if ("COMPLETED".equals(status)) return true;
            if ("REJECTED".equals(status)) {
                LOG.warn("ElevenLabs refused {} runId={}", step.key(), id, failure);
                finish(id, "STOPPED", "ElevenLabs refused " + step.key() + " (" + reason(failure) + "). No voice was made.");
                return false;
            }
            if (status != null) { LOG.warn("Voice outcome unknown for {} runId={}", step.key(), id, failure); return true; }
            if (failure instanceof ResponseStatusException refused && refused.getStatusCode().value() == HttpStatus.CONFLICT.value()) {
                finish(id, "STOPPED", step.key() + " was not sent. " + (refused.getReason() == null ? "Its approved text changed." : refused.getReason()));
                return false;
            }
            throw failure;
        }
    }

    /** Inside the reservation: a Stop, LOCK or render that came first always wins. */
    private void admit(UUID run, Step step) {
        if (jdbc.sql("select id from voice_all_run where id=:run and state='RUNNING' for share").param("run", run).query(UUID.class).optional().isEmpty())
            throw denied("The Director stopped the voices.");
        if (jdbc.sql("""
            select exists(select 1 from episode_director_shot_lock l join episode_package_shot s on s.package_id=l.package_id and s.shot_key=l.shot_key
                where s.id=:shot)
            """).param("shot", step.shot()).query(Boolean.class).single()) throw denied("This SHOT is locked.");
    }

    /** The provider's own short code, never its free text. */
    static String reason(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) if (cause instanceof HttpClientErrorException refused) {
            var found = PROVIDER_REASON.matcher(refused.getResponseBodyAsString());
            return found.find() ? found.group(1).replace('_', ' ') : "HTTP " + refused.getStatusCode().value();
        }
        return "unknown reason";
    }

    private void finish(UUID run, String state, String issue) {
        jdbc.sql("update voice_all_run set state=:state,issue=:issue,updated_at=now() where id=:run and state='RUNNING'").param("state", state)
            .param("issue", issue == null ? null : issue.substring(0, Math.min(500, issue.length()))).param("run", run).update();
    }
}
