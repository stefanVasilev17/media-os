package com.architecturalthinking.mediaos.remotion;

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
public final class Ep0072Shot04WorkerPredecessorController {
    private final JdbcClient jdbc;
    private final MediaObjectStore objects;
    private final String secret;
    private static final String PROJECT_ID="11111111-1111-1111-1111-111111111111";
    private static final String PREVIOUS_COMPOSITION="EP0072-SHOT03-LOCAL-TRUST-V1-VISUAL";

    public Ep0072Shot04WorkerPredecessorController(JdbcClient jdbc,
            MediaObjectStore objects,
            @Value("${MEDIA_OS_RENDER_WORKER_KEY:}") String workerKey){
        this.jdbc=jdbc;this.objects=objects;
        secret=workerKey==null?"":workerKey.trim();
    }

    record Previous(String key,String sha,Long bytes) {}

    @GetMapping("/{renderId}/ep0072-shot04-previous-video")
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
                 join episode_director_shot_lock l on l.render_id=previous.id and l.shot_key='SHOT03'
                 join episode_package_import p on p.id=l.package_id
                where r.id=:id
                  and r.project_id=:project::uuid
                  and r.episode_id is null
                  and r.composition_id=:shot04
                  and r.profile='REVIEW' and r.status='RUNNING'
                  and r.worker_id=:worker
                  and r.width=1920 and r.height=1080 and r.fps=30
                  and r.input_props->>'episodeKey'='EP0072'
                  and r.input_props->>'shotKey'='SHOT04'
                  and r.input_props->>'directorCpuApproved'='true'
                  and r.input_props->>'previewOnly'='false'
                  and r.input_props->>'expectedSourceCommit'=:commit
                  and ep0072_shot04_revision_admitted(r.input_props)
                  and r.input_props->>'sourceSha256'=:sourceSha
                  and p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid and p.id::text=r.input_props->>'packageId'
                  and p.episode_key='EP0072' and p.source_sha256=:sourceSha
                  and r.input_props->>'visualContract'='CHALLENGE-PROOF-V1'
                  and r.input_props->>'renderPurpose'='DIRECTOR_REVIEW'
                  and r.input_props->>'narrationSha256'='ac26a52d1c64429f04a5108a1d82930bd4d17c66ada4bc7f941a470ab38dc762'
                  and exists(select 1 from production_preflight_audit a where a.id::text=r.input_props->>'preflightAuditId'
                      and a.passed=true and a.action_key='POST__API_V1_EPISODE_PACKAGES_9DAC04AA_6177_4A24_8F82_3B76D9242C68_SHOTS_SHOT04_EP0072_RENDER')
                  and r.input_props->>'previousSourceCommit'=:previousCommit
                  and r.input_props->>'previousFrameCount'='846'
                  and r.input_props->>'previousLastEncodedFrame'='845'
                  and previous.id='78328b4d-6d3f-48e9-8ea9-5dc4beb86500'::uuid
                  and previous.input_props->>'packageId'=r.input_props->>'packageId'
                  and previous.input_props->>'episodeKey'='EP0072' and previous.input_props->>'shotKey'='SHOT03'
                  and previous.input_props->>'renderPurpose'='DIRECTOR_REVIEW'
                  and previous.input_props->>'narrationSha256'='9a1258647d84c540ced49771ac50de5ade12284db6f3af42d2069bd9e5522b82'
                  and previous.input_props->>'visualContract'='LOCAL-TRUST-V1'
                  and previous.input_props->>'directorCpuApproved'='true'
                  and previous.project_id=:project::uuid
                  and previous.composition_id=:shot03
                  and previous.profile='REVIEW'
                  and previous.status='SUCCEEDED'
                  and previous.fps=30 and previous.width=1920 and previous.height=1080
                  and previous.duration_in_frames=846
                  and previous.input_props->>'expectedSourceCommit'=:previousCommit
                  and previous.input_props->>'sourceSha256'=:sourceSha
                  and previous.video_sha256=r.input_props->>'previousVideoSha256'
                  and r.input_props->>'previousVideoSha256'='bf5b578ae084992b96b40009d56f75b600d9308857692be26d42c313ba29eecf' and r.input_props->>'previousPngSha256'='28672b36ef94dd31114814824351737888a5f314f8f1cf67564ecda048501239' and r.input_props->>'audioOffsetFrames'='54'
                  and previous.video_object_key='mediaos/media/video/v1/78328b4d-6d3f-48e9-8ea9-5dc4beb86500.mp4'
                  and previous.video_object_bytes=2044877
                  and previous.video_sha256 ~ '^[a-f0-9]{64}$'
                limit 1
                """).param("id",renderId).param("project",PROJECT_ID)
                .param("worker",worker.trim())
                .param("shot04",com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing.COMPOSITION)
                .param("shot03",PREVIOUS_COMPOSITION)
                .param("commit",sourceSha)
                .param("previousCommit",com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing.PREVIOUS_COMMIT)
                .param("sourceSha",com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing.SOURCE_SHA)
                .query((rs,n)->new Previous(rs.getString("k"),rs.getString("sha"),
                        rs.getObject("bytes",Long.class)))
                .optional().orElseThrow(()->new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Authentic verified SHOT04 predecessor is not available to this render."));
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
