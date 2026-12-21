package com.architecturalthinking.mediaos.remotion;

import com.architecturalthinking.mediaos.workflow.Ep007Shot06DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.MediaObjectStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/remotion/renders/worker")
public final class Ep007Shot06WorkerPredecessorController {
    private final JdbcClient jdbc;
    private final MediaObjectStore objects;
    private final String secret;
    private static final String PROJECT_ID="11111111-1111-1111-1111-111111111111";
    private static final String PREVIOUS_COMPOSITION="EP007-SHOT05-RSA-SCALE-V1-VISUAL";

    public Ep007Shot06WorkerPredecessorController(JdbcClient jdbc,
            MediaObjectStore objects,
            @Value("${MEDIA_OS_RENDER_WORKER_KEY:}") String workerKey){
        this.jdbc=jdbc;this.objects=objects;
        secret=workerKey==null?"":workerKey.trim();
    }

    record Previous(String key,String sha,Long bytes) {}

    @GetMapping("/{renderId}/ep007-shot06-previous-video")
    public ResponseEntity<byte[]> predecessor(@PathVariable UUID renderId,
            @RequestHeader(value="X-Media-OS-Worker-Key",required=false) String key,
            @RequestHeader(value="X-Media-OS-Worker",required=false) String worker,
            @RequestHeader(value="X-Media-OS-Worker-Source-Sha",required=false) String sourceSha){
        if(secret.isBlank()||key==null||worker==null||worker.isBlank()
              ||worker.length()>160||sourceSha==null
              ||!sourceSha.matches("[a-f0-9]{40}")
              ||!MessageDigest.isEqual(secret.getBytes(StandardCharsets.UTF_8),
                  key.trim().getBytes(StandardCharsets.UTF_8)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Worker identity and source SHA are required.");
        Previous previous=jdbc.sql("""
               select previous.video_object_key as k,previous.video_sha256 as sha,
                      previous.video_object_bytes as bytes
                 from remotion_render r
                 join remotion_render previous on previous.id=
                      (r.input_props->>'previousRenderId')::uuid
                where r.id=:id
                  and r.project_id=:project::uuid
                  and r.episode_id is null
                  and (r.composition_id=:shot06 or (r.composition_id='AT-FACTORY-REVISION-SHOT'
                    and r.engine_version='AT_FACTORY_REVISION_SHOT_V1'
                    and exists(select 1 from episode_package_scene_render q
                        join episode_package_scene_revision v on v.shot_id=q.shot_id and v.revision=q.revision
                        join episode_package_shot s on s.id=q.shot_id join episode_package_import p on p.id=s.package_id
                        where q.render_id=r.id and p.episode_key='EP007' and s.shot_key='SHOT06'
                        and q.actor_issuer=p.director_issuer and q.actor_subject=p.director_subject
                        and p.id::text=r.input_props->>'packageId' and q.revision::text=r.input_props->>'shotRevision'
                        and v.input_fingerprint=r.input_props->>'inputFingerprint')))
                  and r.profile='REVIEW' and r.status='RUNNING'
                  and r.worker_id=:worker
                  and r.width=1920 and r.height=1080 and r.fps=30
                  and r.input_props->>'episodeKey'='EP007'
                  and r.input_props->>'shotKey'='SHOT06'
                  and r.input_props->>'directorCpuApproved'='true'
                  and r.input_props->>'previewOnly'='false'
                  and r.input_props->>'expectedSourceCommit'=:commit
                  and r.input_props->>'sourceSha256'=:sourceSha
                  and r.input_props->>'previousSourceCommit'=:previousCommit
                  and r.input_props->>'previousFrameCount'=previous.duration_in_frames::text
                  and r.input_props->>'previousLastEncodedFrame'=(previous.duration_in_frames-1)::text
                  and previous.input_props->>'packageId'=r.input_props->>'packageId'
                  and previous.input_props->>'shotKey'='SHOT05'
                  and previous.input_props->>'directorCpuApproved'='true'
                  and previous.project_id=:project::uuid
                  and previous.composition_id=:shot02
                  and previous.profile='REVIEW'
                  and previous.status='SUCCEEDED'
                  and previous.fps=30 and previous.width=1920 and previous.height=1080
                  and previous.duration_in_frames between 600 and 9000
                  and previous.input_props->>'expectedSourceCommit'=:previousCommit
                  and previous.input_props->>'sourceSha256'=:sourceSha
                  and previous.video_sha256=r.input_props->>'previousVideoSha256'
                  and previous.video_object_key is not null
                  and previous.video_object_bytes between 1024 and 33554432
                  and previous.video_sha256 ~ '^[a-f0-9]{64}$'
                limit 1
                """).param("id",renderId).param("project",PROJECT_ID)
                .param("worker",worker.trim())
                .param("shot06",Ep007Shot06DirectorRenderService.COMPOSITION)
                .param("shot02",PREVIOUS_COMPOSITION)
                .param("commit",sourceSha)
                .param("previousCommit",Ep007Shot06DirectorRenderService.PREVIOUS_SOURCE)
                .param("sourceSha",Ep007Shot06DirectorRenderService.SOURCE_SHA)
                .query((rs,n)->new Previous(rs.getString("k"),rs.getString("sha"),
                        rs.getObject("bytes",Long.class)))
                .optional().orElseThrow(()->new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Authentic verified SHOT05 predecessor is not available to this render."));
        if(!previous.key().startsWith(MediaObjectStore.VIDEO_PREFIX))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Predecessor must be stored in private object storage.");
        byte[] bytes=objects.downloadVideoVerified(previous.key(),
                previous.sha(),previous.bytes());
        if(bytes.length<1024||bytes.length>33554432)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Predecessor MP4 exceeded the strict 32 MB shot boundary.");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.valueOf("video/mp4")).body(bytes);
    }
}
