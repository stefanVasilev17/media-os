package com.architecturalthinking.mediaos.workflow;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/v1/episodes/{episodeId}/director-overview")
public class EpisodeDirectorOverviewController {
    private static final Pattern SHOT_KEY = Pattern.compile("^SHOT\\s*([0-9]{1,3})$", Pattern.CASE_INSENSITIVE);

    private final EpisodeWorkspaceService episodes;
    private final JdbcClient jdbc;

    public EpisodeDirectorOverviewController(EpisodeWorkspaceService episodes, JdbcClient jdbc) {
        this.episodes = episodes;
        this.jdbc = jdbc;
    }

    private static final class Shot {
        private final String key;
        private String title;
        private String narration = "";
        private int startSecond = -1;
        private int endSecond = -1;
        private int voiceTotal;
        private int voiceApproved;
        private boolean voiceGenerated;
        private boolean videoLocked;
        private boolean videoDraft;
        private boolean revisionVideoLocked;
        private int lockedRevision;
        private boolean revisedVoiceApproved;
        private String visualDirection = "";
        private String voiceDirection = "";

        private Shot(String key) {
            this.key = key;
            this.title = key;
        }

        private void addScriptBlock(Map<?, ?> block) {
            String heading = string(block.get("sectionTitle"));
            if (heading.isBlank()) heading = string(block.get("title"));
            if (!heading.isBlank()) title = heading;
            String text = string(block.get("narration"));
            if (!text.isBlank()) narration += (narration.isEmpty() ? "" : System.lineSeparator().repeat(2)) + text;
            String direction = string(block.get("voiceDirection"));
            if (!direction.isBlank()) voiceDirection = direction;
            int start = second(block, "startSecond", "editorialStart");
            if (start >= 0) startSecond = startSecond < 0 ? start : Math.min(startSecond, start);
            int end = second(block, "endSecond", "editorialEnd");
            if (end >= 0) endSecond = Math.max(endSecond, end);
        }

        private static int second(Map<?, ?> block, String exact, String editorial) {
            return block.get(exact) instanceof Number number ? number.intValue() : editorialSecond(block.get(editorial));
        }

        private void setSingleVoice(boolean approved) {
            voiceTotal = 1;
            voiceApproved = approved ? 1 : 0;
        }

        private boolean isVoiceLocked() {
            return lockedRevision > 0 ? revisedVoiceApproved : voiceTotal > 0 && voiceTotal == voiceApproved;
        }

        private boolean isVideoLocked() {
            return (lockedRevision == 0 && videoLocked) || revisionVideoLocked;
        }

        private Map<String, Object> toMap() {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("shotKey", key);
            out.put("title", title);
            out.put("narration", narration);
            out.put("startSecond", startSecond);
            out.put("endSecond", endSecond);
            out.put("voiceStatus", effectiveVoiceStatus(lockedRevision, revisedVoiceApproved, voiceTotal, voiceApproved));
            out.put("videoStatus", isVideoLocked() ? "LOCKED" : "PENDING");
            out.put("voiceProgress", voiceApproved + "/" + voiceTotal);
            out.put("voiceHasDraft", voiceGenerated);
            out.put("videoHasDraft", videoDraft);
            out.put("shotRevision", lockedRevision);
            out.put("visualDirection", visualDirection);
            out.put("voiceDirection", voiceDirection);
            return out;
        }
    }

    @GetMapping
    public Map<String, Object> directorOverview(@PathVariable UUID episodeId) {
        episodes.requireRevisionDirectorIfApplicable(episodeId);
        return overview(episodeId);
    }

    Map<String, Object> overview(UUID episodeId) {
        Map<String, Object> episode = episodes.episode(episodeId);
        List<Map<String, Object>> stages = episodes.stages(episodeId);
        Map<String, Shot> shots = new LinkedHashMap<>();
        int revision = addScriptShots(stages, shots);
        addApprovedScenePlans(stages, shots);
        if (revision > 0) {
            addVoiceClips(episodeId, revision, shots);
            addShotVoices(episodeId, revision, shots);
            addOriginalTakes(episodeId, revision, shots);
            addVideoLocks(episodeId, revision, shots);
        }
        addStudioDrafts(episodeId, shots);
        addLockedCorrections(episodeId, shots);
        addRevisedVoices(episodeId, shots);
        if (usesRevisionVideoLocks(episode)) addRevisionVideoLocks(episodeId, revision, stages, shots);
        return response(episodeId, episode, stages, revision, shots);
    }

    private static int addScriptShots(List<Map<String, Object>> stages, Map<String, Shot> shots) {
        Map<String, Object> script = stage(stages, "SCRIPT");
        if (script == null) return 0;
        for (Map<?, ?> block : entries(script, "timeline")) {
            String key = shotKey(block.get("shotKey"));
            if (key != null) shots.computeIfAbsent(key, Shot::new).addScriptBlock(block);
        }
        return ((Number) script.get("revision")).intValue();
    }

    /** Approved SCENE choreography augments script shots without creating voice/video approvals. */
    private static void addApprovedScenePlans(List<Map<String, Object>> stages, Map<String, Shot> shots) {
        Map<String, Object> scene = lockedScene(stages);
        if (scene == null) return;
        for (Map<?, ?> plan : entries(scene, "shots")) {
            Shot shot = shots.get(shotKey(plan.get("shotKey")));
            String approvedVisual = string(plan.get("visualPlanMarkdown"));
            if (shot != null && !approvedVisual.isBlank()) shot.visualDirection = approvedVisual;
        }
    }

    private static Map<String, Object> stage(List<Map<String, Object>> stages, String key) {
        return stages.stream().filter(stage -> key.equals(stage.get("stageKey"))).findFirst().orElse(null);
    }

    private static Map<String, Object> lockedScene(List<Map<String, Object>> stages) {
        return stages.stream().filter(stage -> "SCENE".equals(stage.get("stageKey"))
                && "LOCKED".equals(stage.get("status"))).findFirst().orElse(null);
    }

    private static List<Map<?, ?>> entries(Map<String, Object> stage, String list) {
        if (!(stage.get("artifact") instanceof Map<?, ?> data) || !(data.get(list) instanceof List<?> items))
            return List.of();
        List<Map<?, ?>> entries = new ArrayList<>();
        for (Object item : items) if (item instanceof Map<?, ?> entry) entries.add(entry);
        return entries;
    }

    /** Applies each row to its SHOT; {@code create} adds SHOTs the script does not mention. */
    private void eachShot(JdbcClient.StatementSpec query, Map<String, Shot> shots, boolean create, ShotRow row) {
        query.query((rs, n) -> {
            String key = shotKey(rs.getString("shot_key"));
            Shot shot = key == null ? null : create ? shots.computeIfAbsent(key, Shot::new) : shots.get(key);
            if (shot != null) row.apply(shot, rs);
            return n;
        }).list();
    }

    private interface ShotRow {
        void apply(Shot shot, ResultSet row) throws SQLException;
    }

    private void addVoiceClips(UUID episodeId, int revision, Map<String, Shot> shots) {
        eachShot(jdbc.sql("""
                select shot_key, count(*) as total,
                       count(*) filter (where voice_approved_at is not null) as approved,
                       bool_or(generated_audio is not null) as generated
                from voice_clip_workflow
                where episode_id=:episodeId and script_revision=:revision
                group by shot_key
                """).param("episodeId", episodeId).param("revision", revision), shots, true, (shot, row) -> {
            shot.voiceTotal = row.getInt("total");
            shot.voiceApproved = row.getInt("approved");
            shot.voiceGenerated |= row.getBoolean("generated");
        });
    }

    private void addShotVoices(UUID episodeId, int revision, Map<String, Shot> shots) {
        eachShot(jdbc.sql("""
                select shot_key, shot_title, start_second, end_second,
                       voice_approved_at, generated_audio is not null as generated
                from voice_shot_workflow
                where episode_id=:episodeId and script_revision=:revision
                """).param("episodeId", episodeId).param("revision", revision), shots, true, (shot, row) -> {
            String title = string(row.getString("shot_title"));
            if (!title.isBlank()) shot.title = title;
            if (shot.startSecond < 0) shot.startSecond = row.getInt("start_second");
            if (shot.endSecond < 0) shot.endSecond = row.getInt("end_second");
            if (shot.voiceTotal == 0) shot.setSingleVoice(row.getObject("voice_approved_at") != null);
            shot.voiceGenerated |= row.getBoolean("generated");
        });
    }

    // Episode-aware original Script takes are separate from revision-specific voice
    // and cannot silently change the EP001 voice/visual workflows.
    private void addOriginalTakes(UUID episodeId, int revision, Map<String, Shot> shots) {
        eachShot(jdbc.sql("""
                select shot_key,
                       count(*) filter (where approved_at is not null) as approved,
                       count(*) as total
                from episode_locked_script_voice_take
                where episode_id=:episode and script_revision=:revision
                group by shot_key
                """).param("episode", episodeId).param("revision", revision), shots, false, (shot, row) -> {
            if (shot.voiceTotal != 0) return;
            shot.setSingleVoice(row.getInt("approved") > 0);
            shot.voiceGenerated = row.getInt("total") > 0;
        });
    }

    private void addVideoLocks(UUID episodeId, int revision, Map<String, Shot> shots) {
        eachShot(jdbc.sql("""
                select shot_key from visual_shot_lock
                where episode_id=:episodeId and script_revision=:revision
                """).param("episodeId", episodeId).param("revision", revision), shots, true, (shot, row) -> {
            shot.videoLocked = true;
        });
    }

    private void addStudioDrafts(UUID episodeId, Map<String, Shot> shots) {
        jdbc.sql("""
                select s.shot_number, s.title,
                       count(c.id) as total,
                       count(c.approved_at) as approved,
                       count(c.generated_at) as generated,
                       s.preview_render_id
                from studio_shot s
                left join studio_clip c on c.shot_id=s.id
                where s.episode_id=:episodeId
                group by s.id
                """)
                .param("episodeId", episodeId)
                .query((rs, n) -> {
                    String key = String.format(Locale.ROOT, "SHOT %02d", rs.getInt("shot_number"));
                    Shot shot = shots.computeIfAbsent(key, Shot::new);
                    if (shot.title.equals(key)) shot.title = rs.getString("title");
                    if (shot.voiceTotal == 0 && rs.getInt("total") > 0) {
                        shot.voiceTotal = rs.getInt("total");
                        shot.voiceApproved = rs.getInt("approved");
                    }
                    shot.voiceGenerated |= rs.getInt("generated") > 0;
                    shot.videoDraft |= rs.getObject("preview_render_id") != null;
                    return key;
                }).list();
    }

    // An approved script correction supersedes old audio/render approvals only for
    // the Director status model. The previous recordings and LOCKs remain untouched.
    private void addLockedCorrections(UUID episodeId, Map<String, Shot> shots) {
        eachShot(jdbc.sql("""
                select distinct on (shot_key) shot_key,revision,narration,voice_direction,visual_direction
                from episode_shot_revision
                where episode_id=:episode and status='LOCKED'
                order by shot_key,revision desc
                """).param("episode", episodeId), shots, false, (shot, row) -> {
            shot.lockedRevision = row.getInt("revision");
            shot.narration = row.getString("narration");
            shot.visualDirection = row.getString("visual_direction");
            shot.voiceDirection = row.getString("voice_direction");
        });
    }

    private void addRevisedVoices(UUID episodeId, Map<String, Shot> shots) {
        eachShot(jdbc.sql("""
                select v.shot_key,v.shot_revision
                from episode_revision_voice_take v
                join episode_shot_revision r
                  on r.episode_id=v.episode_id
                  and r.shot_key=v.shot_key and r.revision=v.shot_revision
                where v.episode_id=:episode and v.approved_at is not null
                  and r.status='LOCKED'
                union
                select shot_key,target_revision as shot_revision from episode_revision_effective_voice where episode_id=:episode
                """).param("episode", episodeId), shots, false, (shot, row) -> {
            if (shot.lockedRevision == row.getInt("shot_revision")) shot.revisedVoiceApproved = true;
        });
    }

    /** From EP009 on a SHOT video is locked per script revision and scene plan. */
    private static boolean usesRevisionVideoLocks(Map<String, Object> episode) {
        String number = String.valueOf(episode.get("episodeNumber"));
        return number.matches("EP[0-9]{3}") && Integer.parseInt(number.substring(2)) >= 9;
    }

    private void addRevisionVideoLocks(UUID episodeId, int revision, List<Map<String, Object>> stages,
                                       Map<String, Shot> shots) {
        Map<String, Object> scene = lockedScene(stages);
        int planRevision = scene == null ? -1 : ((Number) scene.get("revision")).intValue();
        jdbc.sql("""
            select l.shot_key,l.shot_revision from episode_revision_video_lock l
            join remotion_render r on r.id=l.render_id and r.episode_id=l.episode_id and r.status='SUCCEEDED'
                and r.video_sha256=l.artifact_sha256 and r.input_props=l.inputs
            join episode_revision_voice_take v on v.id=l.voice_take_id and v.approved_at is not null
            where l.episode_id=:episode and l.script_revision=:script and l.inputs->>'visualPlanRevision'=:plan
            """).param("episode",episodeId).param("script",revision).param("plan",String.valueOf(planRevision))
            .query((rs,n)->{
                Shot shot=shots.get(rs.getString(1));
                if (shot!=null && shot.lockedRevision==rs.getInt(2) && shot.revisedVoiceApproved)
                    shot.revisionVideoLocked=true;
                return rs.getString(1);
            }).list();
    }

    private static Map<String, Object> response(UUID episodeId, Map<String, Object> episode,
                                                List<Map<String, Object>> stages, int revision,
                                                Map<String, Shot> shots) {
        List<Map<String, Object>> orderedShots = shots.values().stream()
                .sorted(Comparator.comparingInt(shot -> Integer.parseInt(shot.key.substring(5))))
                .map(Shot::toMap).toList();
        List<Map<String, Object>> stageSummary = stages.stream().map(stage -> Map.of(
                "stageKey", stage.get("stageKey"), "displayName", stage.get("displayName"),
                "status", stage.get("status"), "revision", stage.get("revision"))).toList();
        boolean legacy = ProductionOverviewService.EPISODE_ID.equals(episodeId);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("episode", episode);
        response.put("legacyEpisode", legacy);
        response.put("scriptRevision", revision);
        response.put("stages", stageSummary);
        response.put("shots", orderedShots);
        response.put("counts", Map.of("total", orderedShots.size(),
                "voiceLocked", shots.values().stream().filter(Shot::isVoiceLocked).count(),
                "videoLocked", shots.values().stream().filter(Shot::isVideoLocked).count()));
        response.put("voiceVideoWriteReady", legacy);
        return response;
    }

    private static String string(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    static String effectiveVoiceStatus(int lockedRevision, boolean revisedVoiceApproved,
                                       int originalTotal, int originalApproved) {
        return lockedRevision > 0
                ? (revisedVoiceApproved ? "LOCKED" : "PENDING")
                : voiceStatus(originalTotal, originalApproved);
    }

    static String voiceStatus(int total, int approved) {
        return total > 0 && approved == total ? "LOCKED" : "PENDING";
    }

    static int editorialSecond(Object value) {
        if (!(value instanceof String text) || !text.matches("\\d{2}:\\d{2}")) return -1;
        int minutes = Integer.parseInt(text.substring(0, 2));
        int seconds = Integer.parseInt(text.substring(3));
        return seconds < 60 ? minutes * 60 + seconds : -1;
    }

    static String shotKey(Object candidate) {
        Matcher match = SHOT_KEY.matcher(string(candidate));
        if (!match.matches()) return null;
        int number = Integer.parseInt(match.group(1));
        return number > 0 ? String.format(Locale.ROOT, "SHOT %02d", number) : null;
    }
}
