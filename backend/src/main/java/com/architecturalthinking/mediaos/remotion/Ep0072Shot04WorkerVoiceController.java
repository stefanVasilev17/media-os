package com.architecturalthinking.mediaos.remotion;

import com.architecturalthinking.mediaos.workflow.MediaObjectStore;
import com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing;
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
public final class Ep0072Shot04WorkerVoiceController {
    private final JdbcClient jdbc;
    private final MediaObjectStore objects;
    private final String secret;

    public Ep0072Shot04WorkerVoiceController(JdbcClient jdbc,MediaObjectStore objects,
            @Value("${MEDIA_OS_RENDER_WORKER_KEY:}") String workerKey) {
        this.jdbc=jdbc;
        this.objects=objects;
        this.secret=workerKey==null?"":workerKey.trim();
    }

    record Take(String type,String key,String sha,Long bytes) {}

    @GetMapping("/{renderId}/ep0072-shot04-selected-voice")
    public ResponseEntity<byte[]> approvedTake(@PathVariable UUID renderId,
            @RequestHeader(value="X-Media-OS-Worker-Key",required=false) String key,
            @RequestHeader(value="X-Media-OS-Worker",required=false) String worker,
            @RequestHeader(value="X-Media-OS-Worker-Source-Sha",required=false) String sourceSha){
        requireWorker(key,worker,sourceSha);
        Take take=jdbc.sql("""
                select t.content_type,t.audio_object_key,t.audio_sha256,
                       t.audio_size_bytes
                  from remotion_render render
                  join episode_package_import p on p.id=(render.input_props->>'packageId')::uuid
                  join episode_package_shot shot on shot.package_id=p.id
                    and shot.shot_key='SHOT04'
                  join episode_package_voice_take t
                    on t.id=(render.input_props->>'voiceTakeId')::uuid
                    and t.shot_id=shot.id
                    and t.revision=(render.input_props->>'scriptRevision')::int
                  join episode_package_voice_choice chosen
                    on chosen.shot_id=shot.id and chosen.take_id=t.id
                   and chosen.revision=t.revision
                 where render.id=:renderId and render.project_id=
                       '11111111-1111-1111-1111-111111111111'::uuid
                   and render.status='RUNNING' and render.worker_id=:worker
                   and render.episode_id is null
                   and render.profile='REVIEW' and render.input_props->>'renderPurpose'='DIRECTOR_REVIEW' and render.width=1920
                   and render.height=1080 and render.fps=30
                   and render.input_props->>'previewOnly'='false'
                   and render.composition_id=:composition
                   and render.input_props->>'expectedSourceCommit'=:commit
                   and ep0072_shot04_revision_admitted(render.input_props)
                   and render.input_props->>'directorCpuApproved'='true'
                   and render.input_props->>'sourceSha256'=:sourceSha
                   and p.episode_key='EP0072' and p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid
                   and render.input_props->>'visualContract'='CHALLENGE-PROOF-V1'
                   and render.input_props->>'previousRenderId'='78328b4d-6d3f-48e9-8ea9-5dc4beb86500'
                   and render.input_props->>'previousSourceCommit'='201ae58d7c65018858e13118af43aa2956e3be0f'
                   and render.input_props->>'previousFrameCount'='846' and render.input_props->>'previousLastEncodedFrame'='845'
                   and render.input_props->>'previousVideoSha256'='bf5b578ae084992b96b40009d56f75b600d9308857692be26d42c313ba29eecf' and render.input_props->>'previousPngSha256'='28672b36ef94dd31114814824351737888a5f314f8f1cf67564ecda048501239' and render.input_props->>'audioOffsetFrames'='54'
                   and exists(select 1 from episode_director_shot_lock l join remotion_render prior on prior.id=l.render_id
                       where l.package_id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid and l.package_id::text=render.input_props->>'packageId'
                         and l.shot_key='SHOT03' and l.render_id='78328b4d-6d3f-48e9-8ea9-5dc4beb86500'::uuid
                         and prior.project_id='11111111-1111-1111-1111-111111111111'::uuid and prior.episode_id is null
                         and prior.composition_id='EP0072-SHOT03-LOCAL-TRUST-V1-VISUAL' and prior.profile='REVIEW' and prior.status='SUCCEEDED'
                         and prior.width=1920 and prior.height=1080 and prior.fps=30 and prior.duration_in_frames=846
                         and prior.input_props->>'expectedSourceCommit'='201ae58d7c65018858e13118af43aa2956e3be0f'
                         and prior.input_props->>'packageId'=l.package_id::text and prior.input_props->>'sourceSha256'='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'
                         and prior.input_props->>'episodeKey'='EP0072' and prior.input_props->>'shotKey'='SHOT03'
                         and prior.input_props->>'visualContract'='LOCAL-TRUST-V1' and prior.input_props->>'narrationSha256'='9a1258647d84c540ced49771ac50de5ade12284db6f3af42d2069bd9e5522b82'
                         and prior.video_sha256=render.input_props->>'previousVideoSha256'
                         and prior.video_object_key='mediaos/media/video/v1/78328b4d-6d3f-48e9-8ea9-5dc4beb86500.mp4'
                         and prior.video_object_bytes=2044877)
                   and exists(select 1 from production_preflight_audit a where a.id::text=render.input_props->>'preflightAuditId' and a.passed=true and a.action_key='POST__API_V1_EPISODE_PACKAGES_9DAC04AA_6177_4A24_8F82_3B76D9242C68_SHOTS_SHOT04_EP0072_RENDER')
                   and ((t.content_type='audio/wav' and t.output_format like 'wav%') or (t.content_type='audio/mpeg' and t.output_format like 'mp3%'))
                   and not exists(select 1 from episode_package_voice_request q where q.shot_id=shot.id and q.status in ('IN_FLIGHT','UNCERTAIN'))
                   and p.source_sha256=:sourceSha
                   and t.storage_status='OBJECT_VERIFIED'
                   and t.audio_object_key is not null
                   and t.audio_sha256 is not null
                   and t.audio_size_bytes between 512 and 25165824
                   and t.revision=(select max(latest.revision)
                       from episode_package_shot_revision latest where latest.shot_id=shot.id)
                   and render.input_props->>'narrationSha256'=
                       t.generated_alignment->>'mediaos_spoken_script_sha256'
                   and chosen.id=(
                     select newest.id from episode_package_voice_choice newest
                     where newest.shot_id=shot.id and newest.revision=t.revision
                     order by newest.selected_at desc,newest.id desc limit 1)
                   and t.audio_sha256=render.input_props->>'audioSha256'
                   and t.generated_alignment->>'mediaos_spoken_script_sha256'=:narrationSha
                   and ceil(t.duration_seconds*30)+54=render.duration_in_frames
                   and t.duration_seconds>0
                 limit 1
                """).param("renderId",renderId).param("worker",worker.trim())
                .param("composition",Ep0072Shot04Timing.COMPOSITION)
                .param("commit",sourceSha.trim())
                .param("sourceSha",Ep0072Shot04Timing.SOURCE_SHA)
                .param("narrationSha",Ep0072Shot04Timing.NARRATION_SHA)
                .query((rs,n)->new Take(rs.getString("content_type"),
                        rs.getString("audio_object_key"),
                        rs.getString("audio_sha256"),
                        rs.getObject("audio_size_bytes",Long.class)))
                .optional().orElseThrow(()->new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Approved current-revision EP0072 SHOT04 Take changed or worker source is stale."));
        if(take.key()==null || take.sha()==null || take.bytes()==null
                || !take.key().startsWith(MediaObjectStore.VOICE_PREFIX+"EP0072/SHOT04/"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Approved EP0072 voice is not a verified private object.");
        byte[] audio=objects.downloadVerified(take.key(),take.sha(),take.bytes());
        if(audio==null||audio.length<512||audio.length>MediaObjectStore.MAX_VOICE_BYTES)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Selected approved audio is missing or exceeds the voice storage limit.");
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(take.type()))
                .body(audio);
    }

    private void requireWorker(String key,String worker,String sourceSha){
        if(secret.isBlank()||key==null||worker==null||worker.isBlank()
                ||worker.length()>160||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}")
                ||!MessageDigest.isEqual(secret.getBytes(StandardCharsets.UTF_8),
                    key.trim().getBytes(StandardCharsets.UTF_8)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Worker authentication and compiled source SHA are mandatory.");
    }
}
