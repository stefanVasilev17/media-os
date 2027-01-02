package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.RemotionRenderController;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Readiness and paid CPU request for the EP004 SHOTs that continue a pinned, Director-locked predecessor
 * (SHOT06 to SHOT15). A subclass only describes its SHOT; every check lives here once.
 */
abstract class Ep004ChainedShotRender {
    public static final String SOURCE_SHA = Ep004Shot01DirectorRenderService.SOURCE_SHA;
    static final int FPS = 30;
    static final int BREATH_FRAMES = 72;
    private static final int MINIMUM_FRAMES = 600;
    private static final int MAXIMUM_FRAMES = 9000;
    private static final Logger LOG = LoggerFactory.getLogger(Ep004ChainedShotRender.class);

    public record CpuRequest(UUID requestId, String expectedNarrationSha256, String expectedSourceCommit,
                             UUID expectedVoiceTakeId, int maximumFrames, Boolean confirmCpuRender) {}

    public record Readiness(boolean ready, String episodeKey, String shotKey, String selectedTakeId,
                            String narrationSha256, String sourceSha256, int durationInFrames,
                            Map<String, Integer> cueFrames, List<Map<String, Object>> verifiedCues,
                            @JsonInclude(JsonInclude.Include.NON_NULL) Map<String, Integer> eventFrames,
                            String expectedSourceCommit, String previousVideoSha256,
                            List<String> blockers, String nextAction) {}

    /** The locked render this SHOT continues from. */
    record Predecessor(String shotKey, String composition, UUID renderId, String commit, int frames) {}

    /** Spoken phrases that drive the picture. {@code name} appears in the blocker codes. */
    record Events(String name, String mismatchCode, List<Map.Entry<String, String>> phrases,
                  List<String> timedAtPhraseEnd, List<EventRule> rules) {}

    enum Relation { AT, BEFORE, FROM, AFTER }

    /** Where an event must fall compared with the start of one original story beat. */
    record EventRule(String event, Relation relation, int beat) {
        boolean holds(int eventFrame, int beatFrame) {
            return switch (relation) {
                case AT -> eventFrame == beatFrame;
                case BEFORE -> eventFrame < beatFrame;
                case FROM -> eventFrame >= beatFrame;
                case AFTER -> eventFrame > beatFrame;
            };
        }
    }

    /**
     * @param narration null for SHOT06 to SHOT08, which were approved before the text itself was pinned
     * @param events    null when the SHOT is driven by its story beats only
     * @param sealed    true when the deployed backend must match the worker and a locked SHOT is refused
     */
    record Shot(String shotKey, String composition, int tailFrames, Predecessor predecessor, String narration,
                List<String> beatIds, Events events, boolean sealed) {}

    private record Selected(String title, String storyJson, int revision, String narration, UUID takeId,
                            String audioKey, String audioSha, Long audioBytes, BigDecimal duration, String alignment) {}

    private record Previous(UUID renderId, String objectKey, String sha256, long bytes, int frames,
                            String sourceCommit, int worldStartFrame) {}

    private final Shot shot;
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final MediaObjectStore storage;
    private final EpisodePackageVoiceReadinessService voices;
    private final EpisodePackageCueTimingVerifier timing;
    final RemotionRenderController renders;

    Ep004ChainedShotRender(Shot shot, JdbcClient jdbc, ObjectMapper mapper, RemotionRenderController renders,
                           MediaObjectStore storage, EpisodePackageVoiceReadinessService voices,
                           EpisodePackageCueTimingVerifier timing) {
        this.shot = shot;
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.renders = renders;
        this.storage = storage;
        this.voices = voices;
        this.timing = timing;
    }

    /** Hands the verified properties to the exact preview method of this SHOT. */
    abstract Map<String, Object> ensurePreview(Map<String, Object> props);

    public Readiness readiness(UUID packageId, String sourceCommit) {
        var director = DirectorIdentity.requireDirector();
        var report = voices.reportOwnedPackage(packageId, director.issuer(), director.subject());
        if (!"EP004".equals(report.episodeKey())) throw conflict("A Director-owned EP004 package is required.");
        var voice = report.shots().stream().filter(s -> shot.shotKey().equals(s.shotKey())).findFirst().orElse(null);
        String source = sourceCommit == null || sourceCommit.isBlank() ? liveWorkerCommit() : sourceCommit;
        Selected selected = selected(packageId, director.issuer(), director.subject());
        Previous previous = lockedPredecessor(packageId);

        List<String> blockers = new ArrayList<>();
        if (!SOURCE_SHA.equals(report.sourceSha256())) blockers.add("EP004_ORIGINAL_SOURCE_CHANGED");
        boolean voiceReady = voice != null && "VOICE_READY".equals(voice.status());
        if (!voiceReady) blockers.add(code("DIRECTOR_APPROVED_ORIGINAL_VOICE_CUES_MISSING"));
        checkTake(selected, voice, blockers);
        checkPredecessor(previous, blockers);
        if (!storage.writable()) blockers.add("PRIVATE_MP4_STORAGE_NOT_WRITABLE");
        int frames = durationInFrames(voice);
        if (frames < MINIMUM_FRAMES || frames > MAXIMUM_FRAMES)
            blockers.add(code("AUDIO_DURATION_OUTSIDE_BOUNDED_RENDER"));
        checkWorker(source, blockers);
        List<Map<String, Object>> cues = voiceReady ? verifiedCues(voice, frames, blockers) : List.of();
        if (selected != null) checkStory(selected, cues, blockers);
        Map<String, Integer> events = voiceReady && selected != null && shot.events() != null
                ? eventFrames(selected, cues, frames, blockers) : Map.of();

        LOG.info("EP004_{}_READINESS source={} ready={} frames={} cues={} blockers={}",
                shot.shotKey(), source, blockers.isEmpty(), frames, cues.size(), blockers);
        return new Readiness(blockers.isEmpty(), "EP004", shot.shotKey(),
                voice == null ? null : voice.selectedTakeId(),
                selected == null ? null : EpisodePackageValidator.sha256(selected.narration()),
                report.sourceSha256(), frames, cueFrames(cues), List.copyOf(cues),
                shot.events() == null ? null : Map.copyOf(events), source,
                previous == null ? null : previous.sha256(), List.copyOf(blockers), nextAction(blockers.isEmpty()));
    }

    public Map<String, Object> queue(UUID packageId, CpuRequest request, UUID auditId) {
        var director = DirectorIdentity.requireDirector();
        requireExplicitApproval(request, auditId);
        Readiness ready = readiness(packageId, request.expectedSourceCommit());
        if (shot.sealed() && alreadyLocked(packageId)) throw conflict(shot.shotKey() + " already Director locked.");
        Selected selected = selected(packageId, director.issuer(), director.subject());
        requireUnchanged(ready, selected, request);
        if (alreadyRequested(packageId, ready, request.expectedSourceCommit()))
            throw conflict("This exact " + shot.shotKey()
                    + " candidate was already queued or succeeded. No duplicate CPU spend.");
        Previous previous = lockedPredecessor(packageId);
        if (previous == null || !Objects.equals(previous.sha256(), ready.previousVideoSha256()))
            throw conflict("Locked " + shot.predecessor().shotKey() + " changed after readiness; no CPU spend.");
        storage.verifyVideoManifest(previous.objectKey(), previous.sha256(), previous.bytes());
        return ensurePreview(renderProps(packageId, request, ready, selected, previous));
    }

    private void checkTake(Selected selected, EpisodePackageVoiceReadinessService.ShotReadiness voice, List<String> blockers) {
        if (selected == null || voice == null
                || !Objects.equals(selected.takeId().toString(), voice.selectedTakeId())) {
            blockers.add(code("DIRECTOR_SELECTED_CURRENT_TAKE_MISSING"));
        } else if (shot.narration() != null && !shot.narration().equals(selected.narration())) {
            blockers.add(code("ORIGINAL_NARRATION_CHANGED"));
        } else if (selected.audioKey() == null
                || !selected.audioKey().startsWith(MediaObjectStore.VOICE_PREFIX + "EP004/" + shot.shotKey() + "/")) {
            blockers.add(code("PRIVATE_APPROVED_TAKE_NOT_VERIFIED"));
        } else {
            try {
                storage.downloadVerified(selected.audioKey(), selected.audioSha(), selected.audioBytes());
            } catch (Exception changed) {
                blockers.add(code("SELECTED_AUDIO_SHA256_OR_STORAGE_CHANGED"));
            }
        }
    }

    private void checkPredecessor(Previous previous, List<String> blockers) {
        Predecessor pinned = shot.predecessor();
        boolean exact = previous != null && pinned.renderId().equals(previous.renderId())
                && pinned.commit().equals(previous.sourceCommit())
                && previous.frames() == pinned.frames() && previous.worldStartFrame() >= MINIMUM_FRAMES;
        if (!exact) {
            blockers.add(pinned.shotKey() + "_PREVIOUS_DIRECTOR_LOCKED_MP4_REQUIRED");
            return;
        }
        try {
            storage.verifyVideoManifest(previous.objectKey(), previous.sha256(), previous.bytes());
        } catch (Exception changed) {
            blockers.add(pinned.shotKey() + "_LOCKED_MP4_SHA256_OR_STORAGE_CHANGED");
        }
    }

    private int durationInFrames(EpisodePackageVoiceReadinessService.ShotReadiness voice) {
        if (voice == null || voice.measuredDurationSeconds() == null) return 0;
        return BREATH_FRAMES + (int) Math.ceil(voice.measuredDurationSeconds().doubleValue() * FPS) + shot.tailFrames();
    }

    private void checkWorker(String source, List<String> blockers) {
        String deployed = System.getenv("RAILWAY_GIT_COMMIT_SHA");
        if (shot.sealed() && deployed != null && !deployed.isBlank() && !deployed.equals(source))
            blockers.add(code("BACKEND_WORKER_SOURCE_MISMATCH"));
        if (!source.matches("[a-f0-9]{40}"))
            blockers.add("MATCHING_" + shot.shotKey() + "_WORKER_SOURCE_COMMIT_REQUIRED");
        else if (!compiledOnLiveWorker(source))
            blockers.add(code("RENDER_SCENE_NOT_COMPILED_ON_LIVE_WORKER"));
    }

    private List<Map<String, Object>> verifiedCues(EpisodePackageVoiceReadinessService.ShotReadiness voice, int frames,
                                                   List<String> blockers) {
        List<Map<String, Object>> verified = new ArrayList<>();
        int previousStart = BREATH_FRAMES - 1;
        for (var cue : voice.verifiedCues()) {
            int start = frameAt(cue.startSeconds());
            int end = frameAt(cue.endSeconds());
            boolean inside = start > previousStart && end >= start && end <= lastCueFrame(frames);
            if (!inside || cue.beatId() == null || !cue.beatId().matches(shot.shotKey() + "_[A-Z0-9_]{3,45}")) {
                blockers.add(code("ALIGNED_CUE_FRAME_OUTSIDE_REAL_AUDIO"));
                break;
            }
            verified.add(Map.of("beatId", cue.beatId(), "anchor", cue.cueAnchor(),
                    "startFrame", start, "endFrame", end));
            previousStart = start;
        }
        if (!verified.stream().map(cue -> String.valueOf(cue.get("beatId"))).toList().equals(shot.beatIds()))
            blockers.add(code("ORIGINAL_VISUAL_CUES_REQUIRED"));
        return verified;
    }

    private void checkStory(Selected selected, List<Map<String, Object>> cues, List<String> blockers) {
        try {
            JsonNode beats = mapper.readTree(selected.storyJson()).path("visualBeats");
            if (!beats.isArray() || beats.size() != cues.size()) {
                blockers.add(code("ORIGINAL_STORY_BEAT_COUNT_MISMATCH"));
                return;
            }
            for (int i = 0; i < beats.size(); i++)
                if (!beats.get(i).path("beatId").asText().equals(cues.get(i).get("beatId"))
                        || !beats.get(i).path("cueAnchor").asText().equals(cues.get(i).get("anchor")))
                    blockers.add(code("ORIGINAL_STORY_CUE_MISMATCH_" + i));
        } catch (Exception unreadable) {
            blockers.add(code("ORIGINAL_STORY_UNREADABLE"));
        }
    }

    private Map<String, Integer> eventFrames(Selected selected, List<Map<String, Object>> cues, int frames,
                                             List<String> blockers) {
        Events events = shot.events();
        Map<String, Integer> found = new LinkedHashMap<>();
        try {
            var resolved = timing.verify(selected.narration(), eventStory(events), selected.alignment(), selected.duration());
            if (!resolved.verified() || resolved.cues().size() != events.phrases().size()) {
                blockers.add(code("EXACT_" + events.name() + "_EVENTS_UNVERIFIED_" + resolved.failureCode()));
                return found;
            }
            int previous = BREATH_FRAMES - 1;
            for (var cue : resolved.cues()) {
                int frame = frameAt(events.timedAtPhraseEnd().contains(cue.beatId()) ? cue.endSeconds() : cue.startSeconds());
                if (frame <= previous || frame >= lastCueFrame(frames))
                    blockers.add(code(events.name() + "_EVENT_CLOCK_INVALID_" + cue.beatId()));
                found.put(cue.beatId(), frame);
                previous = frame;
            }
            if (breaksRule(events, found, cues)) blockers.add(code(events.mismatchCode()));
        } catch (Exception unreadable) {
            blockers.add(code(events.name() + "_ALIGNMENT_UNREADABLE"));
        }
        return found;
    }

    private boolean breaksRule(Events events, Map<String, Integer> found, List<Map<String, Object>> cues) {
        if (found.size() != events.phrases().size() || cues.size() != shot.beatIds().size()) return false;
        return !events.rules().stream().allMatch(rule ->
                rule.holds(found.get(rule.event()), (int) cues.get(rule.beat()).get("startFrame")));
    }

    private String eventStory(Events events) {
        var story = mapper.createObjectNode();
        var beats = story.putArray("visualBeats");
        events.phrases().forEach(phrase ->
                beats.addObject().put("beatId", phrase.getKey()).put("cueAnchor", phrase.getValue()));
        return story.toString();
    }

    private static int frameAt(double seconds) {
        return BREATH_FRAMES + (int) Math.round(seconds * FPS);
    }

    private int lastCueFrame(int frames) {
        return frames - shot.tailFrames() + 8;
    }

    private static Map<String, Integer> cueFrames(List<Map<String, Object>> cues) {
        Map<String, Integer> frames = new LinkedHashMap<>();
        cues.forEach(cue -> frames.put((String) cue.get("beatId"), (Integer) cue.get("startFrame")));
        return Map.copyOf(frames);
    }

    private String nextAction(boolean ready) {
        String previous = shot.predecessor().shotKey();
        return ready
                ? shot.shotKey() + " ready for one explicit Director-approved render. Voice starts after 72 frames; "
                        + previous + " seam is verified."
                : "Verify current approved Take, original cues, locked " + previous
                        + " and compiled worker before any CPU spend.";
    }

    private void requireExplicitApproval(CpuRequest request, UUID auditId) {
        boolean explicit = auditId != null && request != null && request.requestId() != null
                && Boolean.TRUE.equals(request.confirmCpuRender())
                && request.maximumFrames() >= MINIMUM_FRAMES && request.maximumFrames() <= MAXIMUM_FRAMES
                && request.expectedVoiceTakeId() != null && request.expectedNarrationSha256() != null
                && request.expectedNarrationSha256().matches("[a-f0-9]{64}");
        if (!explicit) throw conflict("Audited explicit " + shot.shotKey() + " CPU approval is required.");
    }

    private void requireUnchanged(Readiness ready, Selected selected, CpuRequest request) {
        boolean unchanged = ready.ready() && ready.durationInFrames() <= request.maximumFrames()
                && Objects.equals(ready.expectedSourceCommit(), request.expectedSourceCommit())
                && selected != null && selected.revision() >= 1
                && Objects.equals(ready.selectedTakeId(), request.expectedVoiceTakeId().toString())
                && Objects.equals(ready.narrationSha256(), request.expectedNarrationSha256());
        if (!unchanged)
            throw conflict(shot.shotKey() + " approved Take, source, exact cues or measured duration changed: "
                    + String.join(";", ready.blockers()));
    }

    private Map<String, Object> renderProps(UUID packageId, CpuRequest request, Readiness ready,
                                            Selected selected, Previous previous) {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("episodeKey", "EP004");
        props.put("shotKey", shot.shotKey());
        props.put("durationInFrames", ready.durationInFrames());
        props.put("breathFrames", BREATH_FRAMES);
        props.put("sourceSha256", SOURCE_SHA);
        props.put("previousRenderId", previous.renderId().toString());
        props.put("previousSourceCommit", previous.sourceCommit());
        props.put("previousFrameCount", previous.frames());
        props.put("previousLastEncodedFrame", previous.frames() - 1);
        props.put("worldStartFrame", previous.worldStartFrame() + previous.frames() - 1);
        props.put("previousWorldStartFrame", previous.worldStartFrame());
        props.put("previousVideoSha256", previous.sha256());
        List<Map<String, String>> beats = visualBeats(selected);
        props.put("previous" + titled(shot.predecessor().shotKey()) + "Props", predecessorProps(previous));
        props.put("previewOnly", false);
        props.put("directorCpuApproved", true);
        props.put("scriptRevision", selected.revision());
        props.put("voiceTakeId", ready.selectedTakeId());
        props.put("voiceAudioSha256", selected.audioSha());
        props.put("voiceAudioBytes", selected.audioBytes());
        props.put("narrationSha256", ready.narrationSha256());
        props.put("verifiedCues", ready.verifiedCues());
        if (shot.events() != null) props.put("eventFrames", ready.eventFrames());
        props.put("visualBeats", beats);
        props.put("shotTitle", selected.title());
        props.put("expectedSourceCommit", request.expectedSourceCommit());
        props.put("packageId", packageId.toString());
        props.put("renderRequestId", request.requestId().toString());
        return props;
    }

    private List<Map<String, String>> visualBeats(Selected selected) {
        try {
            List<Map<String, String>> beats = new ArrayList<>();
            for (JsonNode beat : mapper.readTree(selected.storyJson()).path("visualBeats"))
                beats.add(Map.of("beatId", beat.path("beatId").asText(), "cueAnchor", beat.path("cueAnchor").asText(),
                        "direction", beat.path("direction").asText()));
            return beats;
        } catch (Exception unreadable) {
            throw conflict("Original " + shot.shotKey() + " story cannot be parsed.");
        }
    }

    private Map<?, ?> predecessorProps(Previous previous) {
        try {
            JsonNode props = mapper.readTree(jdbc.sql("""
                    select input_props::text from remotion_render
                     where id=:id and status='SUCCEEDED' and composition_id=:composition
                    """).param("id", previous.renderId()).param("composition", shot.predecessor().composition())
                    .query(String.class).single());
            boolean exact = shot.predecessor().shotKey().equals(props.path("shotKey").asText())
                    && props.path("expectedSourceCommit").asText().equals(previous.sourceCommit())
                    && props.path("durationInFrames").asInt() == previous.frames()
                    && props.path("worldStartFrame").asInt() == previous.worldStartFrame();
            if (!exact) throw new IllegalStateException("Previous locked SHOT voice/world source changed.");
            return mapper.convertValue(props, Map.class);
        } catch (Exception unverified) {
            throw conflict("Locked " + shot.predecessor().shotKey()
                    + " original rendering properties cannot be verified.");
        }
    }

    private Selected selected(UUID packageId, String issuer, String subject) {
        return jdbc.sql("""
                select s.title,s.original_visual_story::text as story,
                       rev.revision,rev.narration,t.id as take_id,
                       t.audio_object_key,t.audio_sha256,t.audio_size_bytes,t.duration_seconds,
                       t.generated_alignment::text as alignment
                  from episode_package_import p
                  join episode_package_shot s on s.package_id=p.id and s.shot_key=:shot
                  join lateral(select revision,narration from episode_package_shot_revision
                         where shot_id=s.id order by revision desc limit 1) rev on true
                  join lateral(select take_id from episode_package_voice_choice
                         where shot_id=s.id and revision=rev.revision
                         order by selected_at desc,id desc limit 1) choice on true
                  join episode_package_voice_take t on t.id=choice.take_id
                     and t.shot_id=s.id and t.revision=rev.revision
                 where p.id=:package and p.episode_key='EP004'
                   and p.director_issuer=:issuer and p.director_subject=:subject
                   and t.storage_status='OBJECT_VERIFIED'
                   and t.audio_sha256 ~ '^[a-f0-9]{64}$'
                   and t.audio_size_bytes between 512 and 25165824
                """).param("shot", shot.shotKey()).param("package", packageId)
                .param("issuer", issuer).param("subject", subject)
                .query((rs, n) -> new Selected(rs.getString("title"), rs.getString("story"),
                        rs.getInt("revision"), rs.getString("narration"), rs.getObject("take_id", UUID.class),
                        rs.getString("audio_object_key"), rs.getString("audio_sha256"),
                        rs.getObject("audio_size_bytes", Long.class), rs.getBigDecimal("duration_seconds"),
                        rs.getString("alignment")))
                .optional().orElse(null);
    }

    private Previous lockedPredecessor(UUID packageId) {
        Predecessor pinned = shot.predecessor();
        return jdbc.sql("""
                select r.id,r.video_object_key,r.video_sha256,
                       r.video_object_bytes,r.duration_in_frames,
                       r.input_props->>'expectedSourceCommit' as source_commit,
                       (r.input_props->>'worldStartFrame')::integer as world_start
                  from episode_director_shot_lock l
                  join remotion_render r on r.id=l.render_id
                 where l.package_id=:package and l.shot_key=:shot
                   and r.project_id='11111111-1111-1111-1111-111111111111'::uuid
                   and r.composition_id=:previous and r.profile='REVIEW'
                   and r.status='SUCCEEDED' and r.width=1920 and r.height=1080
                   and r.fps=30 and r.duration_in_frames between 600 and 9000
                   and r.input_props->>'packageId'=:packageText
                   and r.input_props->>'episodeKey'='EP004'
                   and r.input_props->>'shotKey'=:shot
                   and r.input_props->>'sourceSha256'=:source
                   and r.input_props->>'previewOnly'='false'
                   and r.input_props->>'directorCpuApproved'='true'
                   and r.id=:lockedId and r.duration_in_frames=:lockedFrames
                   and r.input_props->>'expectedSourceCommit'=:lockedCommit
                   and r.video_sha256 ~ '^[a-f0-9]{64}$'
                   and r.video_object_bytes between 1024 and 134217728
                   and r.video_object_key is not null
                 limit 1
                """).param("package", packageId).param("packageText", packageId.toString())
                .param("shot", pinned.shotKey()).param("previous", pinned.composition())
                .param("lockedId", pinned.renderId()).param("lockedFrames", pinned.frames())
                .param("lockedCommit", pinned.commit()).param("source", SOURCE_SHA)
                .query((rs, n) -> new Previous(rs.getObject("id", UUID.class), rs.getString("video_object_key"),
                        rs.getString("video_sha256"), rs.getLong("video_object_bytes"),
                        rs.getInt("duration_in_frames"), rs.getString("source_commit"), rs.getInt("world_start")))
                .optional().orElse(null);
    }

    private String liveWorkerCommit() {
        return jdbc.sql("""
                select source_commit from episode_factory_worker_capability
                 where build_checked=true
                   and last_heartbeat_at>now()-interval '120 seconds'
                   and bundled_scenes::text like :scene
                 order by last_heartbeat_at desc limit 1
                """).param("scene", scenePattern()).query(String.class).optional().orElse("");
    }

    private boolean compiledOnLiveWorker(String source) {
        return jdbc.sql("""
                select exists(select 1 from episode_factory_worker_capability
                  where source_commit=:sha and build_checked=true
                    and last_heartbeat_at>now()-interval '120 seconds'
                    and bundled_scenes::text like :scene)
                """).param("sha", source).param("scene", scenePattern()).query(Boolean.class).single();
    }

    private boolean alreadyLocked(UUID packageId) {
        return jdbc.sql("select exists(select 1 from episode_director_shot_lock where package_id=:p and shot_key=:shot)")
                .param("p", packageId).param("shot", shot.shotKey()).query(Boolean.class).single();
    }

    private boolean alreadyRequested(UUID packageId, Readiness ready, String commit) {
        return jdbc.sql("""
                select exists(select 1 from remotion_render
                  where composition_id=:composition
                    and project_id='11111111-1111-1111-1111-111111111111'::uuid
                    and input_props->>'packageId'=:package
                    and input_props->>'voiceTakeId'=:take
                    and input_props->>'narrationSha256'=:narration
                    and input_props->>'expectedSourceCommit'=:commit
                    and status in ('QUEUED','RUNNING','SUCCEEDED'))
                """).param("composition", shot.composition()).param("package", packageId.toString())
                .param("take", ready.selectedTakeId()).param("narration", ready.narrationSha256())
                .param("commit", commit).query(Boolean.class).single();
    }

    private String scenePattern() {
        return "%EP004-" + shot.shotKey() + "%";
    }

    private String code(String reason) {
        return shot.shotKey() + "_" + reason;
    }

    private static String titled(String shotKey) {
        return "Shot" + shotKey.substring(4);
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
