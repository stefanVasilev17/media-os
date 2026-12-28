package com.architecturalthinking.mediaos.remotion;

import com.architecturalthinking.mediaos.workflow.MediaObjectStore;
import com.architecturalthinking.mediaos.workflow.RevisionVoiceMedia;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.HexFormat;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/remotion/renders/worker")
public class EpisodeFactoryWorkerMediaController {
    private final JdbcClient jdbc;
    private final String secret;
    private final MediaObjectStore mediaObjects;

    @Autowired
    public EpisodeFactoryWorkerMediaController(JdbcClient jdbc,
            @Value("${MEDIA_OS_RENDER_WORKER_KEY:}") String workerKey,
            MediaObjectStore mediaObjects) {
        this.jdbc=jdbc;this.secret=workerKey==null?"":workerKey.trim();
        this.mediaObjects=mediaObjects;
    }

    public EpisodeFactoryWorkerMediaController(JdbcClient jdbc,String workerKey){
        this(jdbc,workerKey,null);
    }

    record Media(byte[] bytes,String type,String objectKey,String sha256,Long objectBytes) {}

    record RevisionAudio(byte[] bytes, String type, String sha256) {}

    static boolean matchesRevisionAudio(RevisionAudio audio) {
        if (!"audio/wav".equals(audio.type()) || audio.bytes() == null
                || audio.bytes().length < 44 || audio.bytes().length > 24 * 1024 * 1024) return false;
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(audio.bytes()))
                    .equals(audio.sha256());
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    @GetMapping("/{renderId}/factory-selected-voice")
    public ResponseEntity<byte[]> voice(
            @PathVariable UUID renderId,
            @RequestHeader(value="X-Media-OS-Worker-Key",required=false) String key,
            @RequestHeader(value="X-Media-OS-Worker",required=false) String worker) {
        requireWorker(key,worker);
        var firstPass=jdbc.sql("""
            select t.content_type,t.audio_object_key,t.audio_sha256,t.audio_size_bytes
            from remotion_render r join universal_scene_render_receipt q on q.render_id=r.id
            join universal_scene_package_first_pass_origin o on o.stream_id=q.stream_id
            join episode_package_voice_take t on t.id=o.voice_take_id
            where r.id=:render and r.worker_id=:worker and r.status='RUNNING'
              and universal_scene_first_pass_render_admitted(r.id,r.input_props,false)
            """).param("render",renderId).param("worker",worker.trim())
            .query((rs,n)->new Media(null,rs.getString(1),rs.getString(2),rs.getString(3),rs.getObject(4,Long.class))).optional();
        if(firstPass.isPresent()){
            var take=firstPass.get();
            if(!java.util.Set.of("audio/wav","audio/mpeg").contains(take.type()))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Invalid approved package voice.");
            byte[] bytes=requireStore().downloadVerified(take.objectKey(),take.sha256(),take.objectBytes());
            return ResponseEntity.ok().contentType(MediaType.parseMediaType(take.type())).cacheControl(CacheControl.noStore()).body(bytes);
        }
        var revision = jdbc.sql("""
                select t.audio,t.content_type,r.input_props->>'audioSha256' as sha,
                       t.storage_status,t.audio_object_key,t.audio_sha256,t.audio_size_bytes
                  from remotion_render r join episode_revision_voice_take t
                    on t.episode_id=r.episode_id and t.id::text=r.input_props->>'voiceTakeId'
                   and t.shot_key=r.input_props->>'workspaceShotKey'
                   and exists(select 1 from episode_revision_effective_voice ev
                        where ev.episode_id=r.episode_id and ev.shot_key=t.shot_key and ev.take_id=t.id
                          and ev.target_revision::text=r.input_props->>'shotRevision')
                 where r.id=:render and r.project_id=:project and r.worker_id=:worker and r.status='RUNNING'
                   and r.composition_id=:composition and r.engine_version=:engine and t.approved_at is not null
                   and (not universal_scene_render_required(r.id,r.input_props) or universal_scene_render_admitted(r.id,r.input_props,false))
                """).param("render",renderId).param("worker",worker.trim())
                .param("project",UUID.fromString("11111111-1111-1111-1111-111111111111"))
                .param("composition",RevisionRenderContract.SHOT).param("engine",RevisionRenderContract.SHOT_ENGINE)
                .query((rs,n)->new RevisionAudio(RevisionVoiceMedia.from(rs).read(mediaObjects),rs.getString(2),rs.getString(3))).optional();
        if (revision.isPresent()) {
            var take = revision.get();
            if (!matchesRevisionAudio(take)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Selected revision audio does not match render snapshot.");
            }
            return ResponseEntity.ok().contentType(MediaType.parseMediaType(take.type()))
                    .cacheControl(CacheControl.noStore()).body(take.bytes());
        }
        var packageRevision=jdbc.sql("""
                select t.audio,t.content_type,r.input_props->>'audioSha256' as sha,
                       t.storage_status,t.audio_object_key,t.audio_sha256,t.audio_size_bytes
                from remotion_render r join episode_package_scene_render q on q.render_id=r.id
                join episode_package_scene_revision v on v.shot_id=q.shot_id and v.revision=q.revision
                join episode_package_shot s on s.id=q.shot_id join episode_package_import p on p.id=s.package_id
                join episode_package_voice_take t on t.id=v.voice_take_id and t.shot_id=s.id and t.revision=v.voice_revision
                where r.id=:render and r.project_id=:project and r.worker_id=:worker and r.status='RUNNING'
                  and r.episode_id is null and r.composition_id=:composition and r.engine_version=:engine
                  and q.actor_issuer=p.director_issuer and q.actor_subject=p.director_subject
                  and p.episode_key='EP007' and s.shot_key='SHOT06' and p.id::text=r.input_props->>'packageId'
                  and q.revision::text=r.input_props->>'shotRevision' and v.input_fingerprint=r.input_props->>'inputFingerprint'
                  and t.id::text=r.input_props->>'voiceTakeId' and t.audio_sha256=r.input_props->>'audioSha256'
                  and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                  and t.id=(select c.take_id from episode_package_voice_choice c where c.shot_id=s.id and c.revision=t.revision
                      order by c.selected_at desc,c.id desc limit 1)
                  and not exists(select 1 from episode_package_voice_request req where req.shot_id=s.id and req.status in ('IN_FLIGHT','UNCERTAIN'))
                """).param("render",renderId).param("worker",worker.trim())
                .param("project",UUID.fromString("11111111-1111-1111-1111-111111111111"))
                .param("composition",RevisionRenderContract.SHOT).param("engine",RevisionRenderContract.SHOT_ENGINE)
                .query((rs,n)->new RevisionAudio(RevisionVoiceMedia.from(rs).read(mediaObjects),rs.getString(2),rs.getString(3))).optional();
        if(packageRevision.isPresent()){
            var take=packageRevision.get();
            if(!matchesRevisionAudio(take))throw new ResponseStatusException(HttpStatus.CONFLICT,"Package voice does not match approved render snapshot.");
            return ResponseEntity.ok().contentType(MediaType.parseMediaType(take.type())).cacheControl(CacheControl.noStore()).body(take.bytes());
        }
        var audio=jdbc.sql("""
                select t.audio,t.content_type,t.audio_object_key,t.audio_sha256,t.audio_size_bytes
                  from episode_factory_shot fs
                  join episode_factory_production_run run on run.id=fs.run_id
                  join episode_package_voice_take t
                    on t.id=fs.selected_take_id and t.revision=fs.narration_revision
                  join episode_package_shot s
                    on s.package_id=run.package_id and s.shot_key=fs.shot_key
                   and s.id=t.shot_id
                  join remotion_render r on r.id=fs.last_requested_render
                  join lateral(
                    select c.take_id from episode_package_voice_choice c
                    where c.shot_id=s.id and c.revision=fs.narration_revision
                    order by c.selected_at desc,c.id desc limit 1
                  ) current on current.take_id=t.id
                 where fs.last_requested_render=:render
                   and r.status='RUNNING' and r.worker_id=:worker
                   and r.composition_id='AT-FACTORY-SHOT'
                   and run.verified_pr_commit=r.input_props->>'expectedSourceCommit'
                """).param("render",renderId).param("worker",worker.trim())
                .query((rs,n)->new Media(rs.getBytes("audio"),rs.getString("content_type"),
                        rs.getString("audio_object_key"),rs.getString("audio_sha256"),
                        rs.getObject("audio_size_bytes",Long.class)))
                .optional().orElseThrow(()->
                    new ResponseStatusException(HttpStatus.CONFLICT,
                            "Current Director-approved factory voice is not available for active worker render."));
        byte[] playable=audio.objectKey()!=null
                ?requireStore().downloadVerified(audio.objectKey(),audio.sha256(),audio.objectBytes())
                :audio.bytes();
        if(playable==null||playable.length<100)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Current Director-approved Take audio is missing.");
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(audio.type()))
                .cacheControl(CacheControl.noStore())
                .body(playable);
    }

    @GetMapping("/{targetId}/factory-source/{sourceId}")
    public ResponseEntity<byte[]> source(
            @PathVariable UUID targetId,@PathVariable UUID sourceId,
            @RequestHeader(value="X-Media-OS-Worker-Key",required=false) String key,
            @RequestHeader(value="X-Media-OS-Worker",required=false) String worker) {
        requireWorker(key,worker);
        var predecessor=jdbc.sql("""
            select source.media_type,source.video_object_key,source.video_sha256,source.video_object_bytes
            from remotion_render target join universal_scene_render_receipt q on q.render_id=target.id
            join universal_scene_stream s on s.id=q.stream_id
            join universal_scene_package_first_pass_inputs c on c.shot_id=s.shot_id and c.actor_id=s.actor_id
            join remotion_render source on source.id=c.previous_render_id
            where target.id=:target and target.worker_id=:worker and target.status='RUNNING'
              and source.id=:source and universal_scene_first_pass_render_admitted(target.id,target.input_props,false)
            """).param("target",targetId).param("worker",worker.trim()).param("source",sourceId)
            .query((rs,n)->new Media(null,rs.getString(1),rs.getString(2),rs.getString(3),rs.getObject(4,Long.class))).optional();
        if(predecessor.isPresent()){
            var p=predecessor.get();
            if(!"video/mp4".equals(p.type()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Invalid predecessor media.");
            return ResponseEntity.ok().contentType(MediaType.valueOf("video/mp4")).cacheControl(CacheControl.noStore())
                .body(requireStore().downloadVideoVerified(p.objectKey(),p.sha256(),p.objectBytes()));
        }
        var mp4=jdbc.sql("""
                select source.video_data,source.media_type,source.video_object_key,
                       source.video_sha256,source.video_object_bytes
                  from episode_factory_output_plan plan
                  join episode_factory_production_run run on run.id=plan.run_id
                  join episode_factory_shot shot on shot.run_id=run.id
                   and shot.last_successful_render=:source and shot.director_approved=true
                  join remotion_render target on target.id=plan.render_id
                  join remotion_render source on source.id=shot.last_successful_render
                 where target.id=:target and target.status='RUNNING'
                   and target.worker_id=:worker
                   and target.composition_id in ('AT-FACTORY-MASTER','AT-FACTORY-SHORT')
                   and source.status='SUCCEEDED'
                   and source.composition_id='AT-FACTORY-SHOT'
                   and (source.video_data is not null or source.video_object_key is not null)
                   and run.verified_pr_commit=target.input_props->>'expectedSourceCommit'
                 limit 1
                """).param("source",sourceId).param("target",targetId)
                .param("worker",worker.trim())
                .query((rs,n)->new Media(rs.getBytes("video_data"),
                        rs.getString("media_type"),rs.getString("video_object_key"),
                        rs.getString("video_sha256"),
                        rs.getObject("video_object_bytes",Long.class))).optional().orElseThrow(()->
                    new ResponseStatusException(HttpStatus.FORBIDDEN,
                            "Requested MP4 is not an approved SHOT input for the active factory output job."));
        byte[] sourceBytes=mp4.objectKey()!=null
                ?requireStore().downloadVideoVerified(mp4.objectKey(),mp4.sha256(),mp4.objectBytes())
                :mp4.bytes();
        if(sourceBytes==null||sourceBytes.length<1000
                ||!"video/mp4".equals(mp4.type()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Approved MP4 is invalid.");
        return ResponseEntity.ok().contentType(MediaType.valueOf("video/mp4"))
                .cacheControl(CacheControl.noStore()).body(sourceBytes);
    }

    private MediaObjectStore requireStore(){
        if(mediaObjects==null)throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Private media object store is unavailable.");
        return mediaObjects;
    }

    private void requireWorker(String key,String worker) {
        if(secret.isBlank()||key==null||worker==null||worker.isBlank()
                ||worker.length()>160
                ||!MessageDigest.isEqual(secret.getBytes(StandardCharsets.UTF_8),
                        key.trim().getBytes(StandardCharsets.UTF_8)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Authenticated Remotion CPU worker key and worker ID required.");
    }
}
