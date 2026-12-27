package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

import static com.architecturalthinking.mediaos.workflow.FactoryShotSceneCompiler.*;
import static com.architecturalthinking.mediaos.workflow.ProductionOverviewService.PROJECT_ID;

@RestController
@RequestMapping("/api/v1/episodes/{episodeId}/shot-revisions/{shotKey}/video-lock")
public class EpisodeRevisionVideoReviewController {
    private final EpisodeRevisionVideoController intake;
    private final ShotRevisionService revisions;
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final MediaObjectStore objects;

    public EpisodeRevisionVideoReviewController(EpisodeRevisionVideoController intake, ShotRevisionService revisions,
            JdbcClient jdbc, ObjectMapper mapper, MediaObjectStore objects) {
        this.intake = intake;
        this.revisions = revisions;
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.objects = objects;
    }

    public record Approval(@Min(1) int shotRevision, @NotNull UUID renderId,
                           @NotNull @Pattern(regexp="[a-f0-9]{64}") String artifactSha256,
                           @NotBlank String decision, @NotBlank @Size(min=10,max=1200) String directorNote) {}
    record Asset(UUID render, String key, String hash, long bytes, int frames, String inputs) {}

    @PostMapping
    @Transactional
    public Map<String,Object> lock(@PathVariable UUID episodeId, @PathVariable String shotKey,
                                   @Valid @RequestBody Approval approval) {
        var actor = DirectorIdentity.requireDirector();
        EpisodeWorkspaceService.requireRevisionDirector(jdbc, episodeId);
        if (!intake.ready()) throw conflict("Revision video writes are not enabled.");
        if (!"DIRECTOR_LOCK_VIDEO".equals(approval.decision()) || approval.directorNote().trim().length()<10)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Explicit Video LOCK and Director note required.");
        String episode = intake.lockDraftEpisode(episodeId);
        intake.lockUniversalScene();
        revisions.requirePreviousVideoLocked(episodeId, shotKey);
        var asset = asset(episodeId, approval.renderId());
        if (!asset.hash().equals(approval.artifactSha256())) throw conflict("Selected MP4 checksum changed.");
        var inputs = validateInputs(episodeId, episode, shotKey, approval.shotRevision(), asset);
        var existing = jdbc.sql("select render_id from episode_revision_video_lock where episode_id=:episode and shot_key=:shot")
                .param("episode",episodeId).param("shot",shotKey).query(UUID.class).optional();
        if (existing.isPresent() && !existing.get().equals(asset.render())) throw conflict("Existing Video LOCK is immutable.");
        objects.downloadVideoVerified(asset.key(),asset.hash(),asset.bytes());
        if (existing.isEmpty()) jdbc.sql("""
                insert into episode_revision_video_lock(episode_id,shot_key,shot_revision,script_revision,
                  render_id,artifact_sha256,voice_take_id,inputs,director_note,actor_issuer,actor_subject)
                values(:episode,:shot,:revision,:script,:render,:hash,:voice,cast(:inputs as jsonb),:note,:issuer,:subject)
                """).param("episode",episodeId).param("shot",shotKey).param("revision",approval.shotRevision())
                .param("script",inputs.get("scriptRevision")).param("render",asset.render()).param("hash",asset.hash())
                .param("voice",inputs.get("voiceTakeId")).param("inputs",asset.inputs()).param("note",approval.directorNote().trim())
                .param("issuer",actor.issuer()).param("subject",actor.subject()).update();
        return Map.of("videoLocked",true,"renderId",asset.render(),"artifactSha256",asset.hash(),"shotRevision",approval.shotRevision());
    }

    Asset asset(UUID episode, UUID render) {
        return jdbc.sql("""
            select r.id,r.video_object_key,r.video_sha256,r.video_object_bytes,r.duration_in_frames,r.input_props::text
            from remotion_render r where r.id=:id and r.episode_id=:episode and r.project_id=:project
              and r.status='SUCCEEDED' and r.media_type='video/mp4' and r.composition_id=:composition and r.engine_version=:engine
              and r.video_object_key is not null and r.video_sha256 ~ '^[a-f0-9]{64}$' and r.video_object_bytes>0
              and exists(select 1 from episode_workspace_event e where e.episode_id=r.episode_id
                and e.event_type='REVISION_VIDEO_RENDER_QUEUED' and e.note like r.id::text || ': %'
                and e.revision::text=r.input_props->>'shotRevision')
            """).param("id",render).param("episode",episode).param("project",PROJECT_ID)
                .param("composition",COMPOSITION).param("engine",ENGINE)
                .query((r,n)->new Asset(r.getObject(1,UUID.class),r.getString(2),r.getString(3),r.getLong(4),r.getInt(5),r.getString(6)))
                .optional().orElseThrow(()->conflict("A successful Director-authorized MP4 for this episode is required."));
    }

    Map<String,Object> validateInputs(UUID id, String episode, String shot, int revision, Asset asset) {
        try {
            var manifest = mapper.readTree(asset.inputs());
            var expected = intake.approvedInputs(id,episode,shot,revision,manifest.path("expectedSourceCommit").asText());
            intake.restoreGraphInputs(asset.render(),asset.inputs(),expected);
            Boolean matches = jdbc.sql("select cast(:old as jsonb) - 'retryOf' = cast(:expected as jsonb)")
                    .param("old",asset.inputs()).param("expected",mapper.writeValueAsString(expected)).query(Boolean.class).single();
            if (!Boolean.TRUE.equals(matches) || asset.frames()!=(int)expected.get("durationInFrames"))
                throw conflict("Selected render no longer matches locked Script, Visual Plan, SHOT and approved voice inputs.");
            return expected;
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new IllegalStateException("Invalid render manifest",ex);
        }
    }

    static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT,message);
    }
}
