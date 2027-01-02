package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.RemotionRenderController;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import org.springframework.beans.factory.annotation.Value;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static com.architecturalthinking.mediaos.workflow.Ep0072Shot02Timing.*;

/** Dedicated EP0072/SHOT02 path. It never uses the EP007 V1 source, voice, or composition. */
@Service
public class Ep0072Shot02DirectorRenderService implements DedicatedShotRender {
    private final JdbcClient jdbc;
    private final RemotionRenderController renders;
    private final MediaObjectStore storage;
    private final EpisodePackageCueTimingVerifier verifier;
    private final ObjectMapper mapper;
    private final String approvedCommit;

    public Ep0072Shot02DirectorRenderService(JdbcClient jdbc, RemotionRenderController renders,
            MediaObjectStore storage, EpisodePackageCueTimingVerifier verifier, ObjectMapper mapper,
            @Value("${RAILWAY_GIT_COMMIT_SHA:}") String approvedCommit) {
        this.jdbc=jdbc; this.renders=renders; this.storage=storage; this.verifier=verifier; this.mapper=mapper; this.approvedCommit=approvedCommit;
    }
    public record Readiness(boolean ready,String episodeKey,String shotKey,String packageId,String selectedTakeId,
                            String narrationSha256,String sourceSha256,int durationInFrames,Map<String,Integer> cueFrames,
                            String expectedSourceCommit,List<String> blockers,String nextAction) {}
    private record Selected(String sourceSha,String story,int revision,String narration,UUID takeId,
                            String alignment,BigDecimal duration,String objectKey,String audioSha,String spokenSha,
                            String contentType,String outputFormat,boolean unresolved) {}

    private UUID ownedShot(UUID packageId, boolean lock) {
        var actor=DirectorIdentity.requireDirector();
        if(!UUID.fromString(PACKAGE).equals(packageId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"EP0072 SHOT02 not found for this Director.");
        String sql="""
                select s.id from episode_package_shot s join episode_package_import p on p.id=s.package_id
                where p.id=:packageId and p.episode_key='EP0072' and s.shot_key='SHOT02'
                  and p.director_issuer=:issuer and p.director_subject=:subject
                """ + (lock?" for update of s":"");
        return jdbc.sql(sql).param("packageId",packageId).param("issuer",actor.issuer()).param("subject",actor.subject())
                .query(UUID.class).optional().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"EP0072 SHOT02 not found for this Director."));
    }

    private Selected selected(UUID shotId, UUID packageId) {
        return jdbc.sql("""
                select p.source_sha256,s.original_visual_story::text as story,r.revision,r.narration,t.id as take_id,
                       t.generated_alignment::text as alignment,t.duration_seconds,t.audio_object_key,t.audio_sha256,
                       t.generated_alignment->>'mediaos_spoken_script_sha256' as spoken_sha,t.content_type,t.output_format,
                       exists(select 1 from episode_package_voice_request req where req.shot_id=s.id and req.status in ('IN_FLIGHT','UNCERTAIN')) as unresolved
                  from episode_package_import p
                  join episode_package_shot s on s.package_id=p.id and s.shot_key='SHOT02' and s.id=:shot
                  join lateral(select revision,narration from episode_package_shot_revision where shot_id=s.id order by revision desc limit 1) r on true
                  join lateral(select take_id from episode_package_voice_choice where shot_id=s.id and revision=r.revision order by selected_at desc,id desc limit 1) choice on true
                  join episode_package_voice_take t on t.id=choice.take_id and t.shot_id=s.id and t.revision=r.revision
                 where p.id=:packageId and p.episode_key='EP0072'
                   and t.storage_status='OBJECT_VERIFIED' and t.audio_sha256 ~ '^[a-f0-9]{64}$'
                   and t.audio_size_bytes between 512 and 25165824
                """).param("shot",shotId).param("packageId",packageId)
                .query((rs,row)->new Selected(rs.getString("source_sha256"),rs.getString("story"),rs.getInt("revision"),rs.getString("narration"),
                        rs.getObject("take_id",UUID.class),rs.getString("alignment"),rs.getBigDecimal("duration_seconds"),rs.getString("audio_object_key"),
                        rs.getString("audio_sha256"),rs.getString("spoken_sha"),rs.getString("content_type"),rs.getString("output_format"),rs.getBoolean("unresolved")))
                .optional().orElse(null);
    }

    record Previous(String key,String sha,long bytes) {}

    /** A real, owner-scoped immutable lock is required, not just a successful predecessor render. */
    private Previous previous(UUID packageId){
        var actor=DirectorIdentity.requireDirector();
        Previous result=jdbc.sql("""
            select r.video_object_key,r.video_sha256,r.video_object_bytes
              from episode_director_shot_lock l
              join episode_package_import p on p.id=l.package_id
              join remotion_render r on r.id=l.render_id
             where p.id=:package and p.episode_key='EP0072' and p.source_sha256=:source
               and p.director_issuer=:issuer and p.director_subject=:subject
               and l.shot_key='SHOT01' and l.render_id=:render
               and r.project_id='11111111-1111-1111-1111-111111111111'::uuid and r.episode_id is null
               and r.composition_id='EP0072-SHOT01-P2-V4-VISUAL' and r.profile='REVIEW' and r.status='SUCCEEDED'
               and r.width=1920 and r.height=1080 and r.fps=30 and r.duration_in_frames=929
               and r.input_props->>'episodeKey'='EP0072' and r.input_props->>'shotKey'='SHOT01'
               and r.input_props->>'packageId'=p.id::text and r.input_props->>'sourceSha256'=:source
               and r.input_props->>'expectedSourceCommit'=:previousCommit
               and r.input_props->>'narrationSha256'='1e6c9a07697991271b12dc824acdb6857413ad0853f43440ed6fecf5a1ff8029'
               and r.input_props->>'visualSha256'='358213ec1fa422e5481456a3c964ee853225492945dacf24c62ac6de70e4886f'
               and r.input_props->>'renderPurpose'='DIRECTOR_REVIEW'
               and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
               and r.video_object_key=:key and r.video_sha256 ~ '^[a-f0-9]{64}$'
               and r.video_object_bytes between 1024 and 33554432
            """).param("package",packageId).param("source",SOURCE_SHA).param("issuer",actor.issuer()).param("subject",actor.subject())
            .param("render",UUID.fromString(PREVIOUS_RENDER)).param("previousCommit",PREVIOUS_COMMIT)
            .param("key",MediaObjectStore.videoKey(UUID.fromString(PREVIOUS_RENDER)))
            .query((rs,i)->new Previous(rs.getString(1),rs.getString(2),rs.getLong(3))).optional().orElse(null);
        if(result==null)return null;
        try{storage.verifyVideoManifest(result.key(),result.sha(),result.bytes());return result;}
        catch(Exception unavailable){return null;}
    }
    private Map<String,Integer> detailFrames(Selected take,int frames) throws Exception {
        var story=mapper.writeValueAsString(Map.of("visualBeats",DETAIL_ANCHORS));
        var verified=verifier.verify(take.narration(),story,take.alignment(),take.duration());
        if(!verified.verified())throw new IllegalArgumentException("DETAIL_PROVIDER_CUES_NOT_VERIFIED:"+verified.failureCode());
        return Ep0072Shot02Timing.details(take.duration(),verified.cues(),frames);
    }
    @Override
    public String composition() {
        return COMPOSITION;
    }

    @Override
    public Readiness readiness(UUID packageId, String sourceCommit) {
        return readiness(packageId);
    }

    public Readiness readiness(UUID packageId) { return evaluate(packageId,selected(ownedShot(packageId,false),packageId)); }

    static boolean supportedReviewAudio(String contentType,String outputFormat) {
        return outputFormat != null && (("audio/wav".equals(contentType) && outputFormat.startsWith("wav"))
                || ("audio/mpeg".equals(contentType) && outputFormat.startsWith("mp3")));
    }

    private Readiness evaluate(UUID packageId, Selected take) {
        var blockers=new ArrayList<String>();
        blockers.add("EP0072_SHOT02_DIRECTOR_APPROVED_V3_PINNED");
        if(previous(packageId)==null)blockers.add("DIRECTOR_LOCKED_SHOT01_V10_PREDECESSOR_NOT_VERIFIED");
        if(Boolean.TRUE.equals(jdbc.sql("select exists(select 1 from episode_director_shot_lock where package_id=:package and shot_key='SHOT02')").param("package",packageId).query(Boolean.class).single()))blockers.add("SHOT02_ALREADY_LOCKED");
        if(take==null) {
            blockers.add("DIRECTOR_APPROVED_CURRENT_TAKE_MISSING");
            return new Readiness(false,"EP0072","SHOT02",packageId.toString(),null,null,SOURCE_SHA,0,Map.of(),approvedCommit,List.copyOf(blockers),"Resolve admission blockers and approve a current revision Take.");
        }
        String narrationSha=EpisodePackageValidator.sha256(take.narration());
        if(!NARRATION_SHA.equals(narrationSha))blockers.add("LOCKED_NARRATION_CHANGED");
        if(!SOURCE_SHA.equals(take.sourceSha()))blockers.add("ORIGINAL_SOURCE_SHA_MISMATCH");
        if(!NARRATION_SHA.equals(take.spokenSha()))blockers.add("SELECTED_AUDIO_NARRATION_SHA_MISMATCH");
        if(take.unresolved())blockers.add("PAID_VOICE_REQUEST_IN_FLIGHT_OR_UNCERTAIN");
        if(take.objectKey()==null||!take.objectKey().startsWith(MediaObjectStore.VOICE_PREFIX+"EP0072/SHOT02/"))blockers.add("APPROVED_TAKE_PRIVATE_OBJECT_MISSING");
        // Private review accepts the exact approved MP3 or PCM WAV source; the worker verifies bytes and codec.
        if(!supportedReviewAudio(take.contentType(),take.outputFormat()))blockers.add("APPROVED_TAKE_AUDIO_FORMAT_UNSUPPORTED");
        if(!storage.writable())blockers.add("P0_PRIVATE_VIDEO_STORAGE_NOT_WRITABLE");
        int frames=0; Map<String,Integer> cueFrames=Map.of();
        try {
            var alignment=verifier.verify(take.narration(),take.story(),take.alignment(),take.duration());
            if(!alignment.verified()) blockers.add("PROVIDER_CUES_NOT_VERIFIED:"+alignment.failureCode());
            else {
                var timeline=Ep0072Shot02Timing.calculate(take.duration(),alignment.cues());
                frames=timeline.durationInFrames();cueFrames=timeline.cueFrames();
                var detail=detailFrames(take,frames);
                Ep0072Shot02Timing.validate(cueFrames,detail,frames);
            }
        }catch(Exception invalid){blockers.add("REAL_CUE_TIMELINE_INVALID:"+invalid.getMessage());}
        if(approvedCommit==null||!approvedCommit.matches("[a-f0-9]{40}"))blockers.add("SHARED_WORKER_SOURCE_SHA_REQUIRED");
        else if(!Boolean.TRUE.equals(jdbc.sql("""
                    select exists(select 1 from episode_factory_worker_capability where source_commit=:sha and build_checked=true
                    and last_heartbeat_at>now()-interval '120 seconds' and bundled_scenes @> '["EP0072-SHOT02"]'::jsonb)
                    """).param("sha",approvedCommit).query(Boolean.class).single()))blockers.add("MATCHING_C03_SCENE_NOT_PROVED_BY_SHARED_WORKER");
        return new Readiness(blockers.isEmpty(),"EP0072","SHOT02",packageId.toString(),take.takeId().toString(),narrationSha,take.sourceSha(),frames,cueFrames,approvedCommit,List.copyOf(blockers),
                blockers.isEmpty()?"An explicit Director CPU approval may queue one private C03 review render; publication is not approved.":"Resolve all blockers; no CPU render authorized.");
    }

    public Map<String,Object> latest(UUID packageId) {
        ownedShot(packageId,false);
        var actor=DirectorIdentity.requireDirector();
        UUID id=jdbc.sql("""
                select r.id from remotion_render r join episode_package_import p on p.id::text=r.input_props->>'packageId'
                 where p.id=:packageId and p.episode_key='EP0072' and p.source_sha256=:source and p.director_issuer=:issuer and p.director_subject=:subject
                   and r.project_id='11111111-1111-1111-1111-111111111111'::uuid and r.composition_id=:composition and r.profile='REVIEW'
                   and r.id=:render and r.status='SUCCEEDED' and r.input_props->>'expectedSourceCommit'=:commit
                   and r.duration_in_frames=:frames and r.input_props->>'shotKey'='SHOT02'
                """).param("packageId",packageId).param("source",SOURCE_SHA).param("issuer",actor.issuer()).param("subject",actor.subject()).param("composition",COMPOSITION)
                .param("render",UUID.fromString(DIRECTOR_APPROVED_RENDER)).param("commit",DIRECTOR_APPROVED_VISUAL_COMMIT).param("frames",DIRECTOR_APPROVED_FRAMES)
                .query(UUID.class).optional().orElse(null);
        return id==null?Map.of("status","EMPTY","compositionId",COMPOSITION):renders.render(id);
    }

    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Map<String,Object> queue(UUID packageId,CpuRequest request,UUID auditId) {
        UUID shotId=ownedShot(packageId,true); // Same lock as Voice Studio save/approve; all following reads are current.
        if(auditId==null||request==null||request.requestId()==null||!Boolean.TRUE.equals(request.confirmCpuRender())||request.expectedVoiceTakeId()==null||request.maximumFrames()<MIN_FRAMES||request.maximumFrames()>MAX_FRAMES)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Explicit audited Director approval required.");
        String action=("POST_"+ ("/api/v1/episode-packages/"+packageId+"/shots/SHOT02/ep0072-render").replaceAll("[^A-Za-z0-9]+","_")).toUpperCase(java.util.Locale.ROOT);
        if(!Boolean.TRUE.equals(jdbc.sql("select exists(select 1 from production_preflight_audit where id=:audit and passed=true and action_key=:action)").param("audit",auditId).param("action",action).query(Boolean.class).single()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Verified creation preflight audit required.");
        Selected take=selected(shotId,packageId); Readiness ready=evaluate(packageId,take);
        if(!ready.ready()||!Objects.equals(ready.expectedSourceCommit(),request.expectedSourceCommit())||ready.durationInFrames()>request.maximumFrames()||!Objects.equals(ready.selectedTakeId(),request.expectedVoiceTakeId().toString())||!Objects.equals(ready.narrationSha256(),request.expectedNarrationSha256()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Render preflight changed or blocked: "+String.join(";",ready.blockers()));
        // Any in-flight render or completed render for this exact revision/take is protected. A failed job needs an explicit new request.
        if(Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render where composition_id=:composition and project_id='11111111-1111-1111-1111-111111111111'::uuid and input_props->>'packageId'=:packageId
                    and (status in ('QUEUED','RUNNING') or (status='SUCCEEDED' and input_props->>'voiceTakeId'=:take and input_props->>'expectedSourceCommit'=:commit) or input_props->>'renderRequestId'=:request))
                """).param("composition",COMPOSITION).param("packageId",packageId.toString()).param("take",ready.selectedTakeId()).param("commit",approvedCommit).param("request",request.requestId().toString()).query(Boolean.class).single()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Existing render/request found; inspect status instead of repeating CPU work.");
        Previous previous=previous(packageId);
        if(previous==null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Locked SHOT01 V10 predecessor not verified.");
        Map<String,Integer> detail;
        try{detail=detailFrames(take,ready.durationInFrames());validate(ready.cueFrames(),detail,ready.durationInFrames());}
        catch(Exception invalid){throw new ResponseStatusException(HttpStatus.CONFLICT,"Verified SHOT02 detail cues unavailable.",invalid);}
        Map<String,Object> props=new LinkedHashMap<>();
        props.put("durationInFrames",ready.durationInFrames());props.put("sourceSha256",SOURCE_SHA);props.put("visualContract",VISUAL_CONTRACT);props.put("worldStartFrame",0);props.put("previewOnly",false);props.put("renderPurpose","DIRECTOR_REVIEW");
        props.put("detailFrames",detail);props.put("previousRenderId",PREVIOUS_RENDER);props.put("previousSourceCommit",PREVIOUS_COMMIT);
        props.put("previousFrameCount",929);props.put("previousLastEncodedFrame",928);props.put("previousVideoSha256",previous.sha());
        props.put("voiceTakeId",ready.selectedTakeId());props.put("scriptRevision",take.revision());props.put("narrationSha256",NARRATION_SHA);props.put("cueFrames",ready.cueFrames());props.put("audioSha256",take.audioSha());
        props.put("episodeKey","EP0072");props.put("shotKey","SHOT02");props.put("expectedSourceCommit",approvedCommit);props.put("packageId",packageId.toString());props.put("directorCpuApproved",true);props.put("renderRequestId",request.requestId().toString());props.put("preflightAuditId",auditId.toString());
        return renders.ensureVerifiedEp0072Shot02Preview(props);
    }
}
