package com.architecturalthinking.mediaos.remotion;

import com.architecturalthinking.mediaos.workflow.MediaObjectStore;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

/**
 * Serves the approved voice and the previous MP4 to the worker for every dedicated EP004 and EP005 SHOT.
 * Which SHOTs exist is decided by {@link DedicatedShot}; any other route answers 404.
 */
@RestController
@RequestMapping("/api/v1/remotion/renders/worker")
final class WorkerShotMediaController {
    private static final int MIN_VOICE_BYTES = 512;
    private static final int MIN_VIDEO_BYTES = 1024;

    private final JdbcClient jdbc;
    private final MediaObjectStore objects;
    private final WorkerAuthentication authentication;

    WorkerShotMediaController(JdbcClient jdbc, MediaObjectStore objects, WorkerAuthentication authentication) {
        this.jdbc = jdbc;
        this.objects = objects;
        this.authentication = authentication;
    }

    private record StoredObject(String contentType, String key, String sha, long bytes) {}

    @GetMapping("/{renderId}/{episode:ep\\d+}-{shotKey:shot\\d+}-selected-voice")
    ResponseEntity<byte[]> selectedVoice(@PathVariable UUID renderId, @PathVariable String episode,
            @PathVariable String shotKey,
            @RequestHeader(value = "X-Media-OS-Worker-Key", required = false) String key,
            @RequestHeader(value = "X-Media-OS-Worker", required = false) String worker,
            @RequestHeader(value = "X-Media-OS-Worker-Source-Sha", required = false) String sourceSha) {
        authentication.require(key, worker, sourceSha);
        DedicatedShot shot = DedicatedShot.find(episode, shotKey).orElseThrow(WorkerShotMediaController::unknownShot);
        ShotVoiceQuery query = new ShotVoiceQuery(shot, new RunningRender(renderId, worker.trim(), sourceSha));
        StoredObject take = jdbc.sql(query.sql()).params(query.where().values())
                .query((rs, row) -> new StoredObject(rs.getString("content_type"), rs.getString("audio_object_key"),
                        rs.getString("audio_sha256"), rs.getLong("audio_size_bytes")))
                .optional().orElseThrow(() -> conflict("Approved current-revision " + shot.label()
                        + " Take changed or worker source is stale."));
        requirePrefix(take, MediaObjectStore.VOICE_PREFIX + shot.episode() + "/" + shot.key() + "/");
        byte[] audio = objects.downloadVerified(take.key(), take.sha(), take.bytes());
        return privateMedia(audio, MIN_VOICE_BYTES, MediaObjectStore.MAX_VOICE_BYTES,
                MediaType.parseMediaType(take.contentType()));
    }

    @GetMapping("/{renderId}/{episode:ep\\d+}-{shotKey:shot\\d+}-previous-video")
    ResponseEntity<byte[]> previousVideo(@PathVariable UUID renderId, @PathVariable String episode,
            @PathVariable String shotKey,
            @RequestHeader(value = "X-Media-OS-Worker-Key", required = false) String key,
            @RequestHeader(value = "X-Media-OS-Worker", required = false) String worker,
            @RequestHeader(value = "X-Media-OS-Worker-Source-Sha", required = false) String sourceSha) {
        authentication.require(key, worker, sourceSha);
        DedicatedShot shot = DedicatedShot.find(episode, shotKey).filter(DedicatedShot::continuesPrevious)
                .orElseThrow(WorkerShotMediaController::unknownShot);
        ShotPredecessorQuery query =
                new ShotPredecessorQuery(shot, new RunningRender(renderId, worker.trim(), sourceSha));
        StoredObject video = jdbc.sql(query.sql()).params(query.where().values())
                .query((rs, row) -> new StoredObject("video/mp4", rs.getString("video_object_key"),
                        rs.getString("video_sha256"), rs.getLong("video_object_bytes")))
                .optional().orElseThrow(() -> conflict("Exact verified " + shot.previous().label()
                        + " predecessor is not available to this render."));
        requirePrefix(video, MediaObjectStore.VIDEO_PREFIX);
        byte[] bytes = objects.downloadVideoVerified(video.key(), video.sha(), video.bytes());
        return privateMedia(bytes, MIN_VIDEO_BYTES, query.maxBytes(), MediaType.valueOf(video.contentType()));
    }

    private static void requirePrefix(StoredObject object, String prefix) {
        if (!Optional.ofNullable(object.key()).orElse("").startsWith(prefix))
            throw conflict("Approved media is not a verified private object.");
    }

    private static ResponseEntity<byte[]> privateMedia(byte[] body, long min, long max, MediaType type) {
        if (body == null || body.length < min || body.length > max)
            throw conflict("Approved media is missing or exceeds its storage limit.");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(type).body(body);
    }

    private static ResponseStatusException unknownShot() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No dedicated media route for this SHOT.");
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
