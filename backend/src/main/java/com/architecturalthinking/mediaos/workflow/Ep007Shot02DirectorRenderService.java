package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.RemotionRenderController;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class Ep007Shot02DirectorRenderService {
    public static final String COMPOSITION="EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL";
    public static final String SOURCE_SHA="7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104";
    public static final String PREVIOUS_RENDER="5938d36f-14c2-4baa-af4b-9127a9ddab14";
    public static final String PREVIOUS_SOURCE="cb2585de3de7fe518d855da2477dfbd83c154e21";
    public static final String PREVIOUS_COMPOSITION="EP007-SHOT01-RSA-TRUST-V1-VISUAL";
    public static final int PREVIOUS_FRAMES=1133;
    public static final int FPS=30;
    public static final int BREATH_FRAMES=0;
    public static final String NARRATION_SHA="2f63594b16b2f4b2622c240d70240aa472d03e9ae09dd0581ded2568fd598184";
    public static final List<String> BEAT_IDS=List.of("S02_B01","S02_B02","S02_B03","S02_B04","S02_B05","S02_B06","S02_B07","S02_B08","S02_B09");
    static final List<Map<String,String>> SEMANTIC_ANCHORS=List.of(
            Map.of("beatId","S02_B01","cueAnchor","private message to your bank"),
            Map.of("beatId","S02_B02","cueAnchor","networks and machines that do not belong to you"),
            Map.of("beatId","S02_B03","cueAnchor","copy the data"),
            Map.of("beatId","S02_B04","cueAnchor","Encryption changes"),
            Map.of("beatId","S02_B05","cueAnchor","called plaintext"),
            Map.of("beatId","S02_B06","cueAnchor","called ciphertext"),
            Map.of("beatId","S02_B07","cueAnchor","It can still be copied"),
            Map.of("beatId","S02_B08","cueAnchor","without the right secret"),
            Map.of("beatId","S02_B09","cueAnchor","never met before"));

    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final RemotionRenderController renders;
    private final MediaObjectStore storage;
    private final EpisodePackageCueTimingVerifier verifier;
    private final String approvedCommit;

    public Ep007Shot02DirectorRenderService(JdbcClient jdbc,ObjectMapper mapper,
            RemotionRenderController renders,MediaObjectStore storage,EpisodePackageCueTimingVerifier verifier,
            @org.springframework.beans.factory.annotation.Value("${RAILWAY_GIT_COMMIT_SHA:}") String approvedCommit){
        this.jdbc=jdbc;this.mapper=mapper;this.renders=renders;this.storage=storage;this.verifier=verifier;this.approvedCommit=approvedCommit;
    }

    public record CpuRequest(UUID requestId,String expectedNarrationSha256,
            String expectedSourceCommit,UUID expectedVoiceTakeId,
            int maximumFrames,Boolean confirmCpuRender) {}

    public record Readiness(boolean ready,String episodeKey,String shotKey,
            String selectedTakeId,String narrationSha256,
            String sourceSha256,int durationInFrames,
            Map<String,Integer> cueFrames,String expectedSourceCommit,
            List<String> blockers,String nextAction) {}

    record Selected(String sourceSha,String storyJson,int revision,String narration,
                    UUID takeId,String delivery,String alignmentJson,
                    BigDecimal duration,String objectKey,String audioSha,String spokenSha,boolean unresolved) {}

    private Selected selected(UUID packageId){
        DirectorIdentity.Actor director=DirectorIdentity.requireDirector();
        return jdbc.sql("""
                select p.source_sha256,s.original_visual_story::text as story,
                       r.revision,r.narration,t.id as take_id,
                       t.generated_alignment->>'mediaos_delivery_mode' as delivery,
                       t.generated_alignment::text as alignment,
                       t.duration_seconds,t.audio_object_key,t.audio_sha256,
                       t.generated_alignment->>'mediaos_spoken_script_sha256' as spoken_sha,
                       exists(select 1 from episode_package_voice_request req where req.shot_id=s.id and req.status in ('IN_FLIGHT','UNCERTAIN')) as unresolved
                  from episode_package_import p
                  join episode_package_shot s on s.package_id=p.id
                    and s.shot_key='SHOT02'
                  join lateral(
                    select revision,narration
                      from episode_package_shot_revision
                     where shot_id=s.id order by revision desc limit 1
                  ) r on true
                  join lateral(
                    select take_id from episode_package_voice_choice
                     where shot_id=s.id and revision=r.revision
                     order by selected_at desc,id desc limit 1
                  ) choice on true
                  join episode_package_voice_take t
                    on t.id=choice.take_id and t.shot_id=s.id
                   and t.revision=r.revision
                 where p.id=:packageId and p.episode_key='EP007'
                   and t.storage_status='OBJECT_VERIFIED' and t.audio_sha256 ~ '^[a-f0-9]{64}$'
                   and t.audio_size_bytes between 512 and 25165824
                   and p.director_issuer=:issuer and p.director_subject=:subject
                """)
                .param("packageId",packageId).param("issuer",director.issuer())
                .param("subject",director.subject())
                .query((rs,row)->new Selected(rs.getString("source_sha256"),
                        rs.getString("story"),rs.getInt("revision"),
                        rs.getString("narration"),
                        rs.getObject("take_id",UUID.class),
                        rs.getString("delivery"),rs.getString("alignment"),
                        rs.getBigDecimal("duration_seconds"),rs.getString("audio_object_key"),rs.getString("audio_sha256"),rs.getString("spoken_sha"),rs.getBoolean("unresolved")))
                .optional().orElse(null);
    }

    record Previous(String sha) {}
    private Previous previous(UUID packageId){
        var actor=DirectorIdentity.requireDirector();
        return jdbc.sql("""
            select r.video_sha256
              from remotion_render r join episode_package_import p on p.id::text=r.input_props->>'packageId'
             where p.id=:packageId and p.episode_key='EP007'
               and p.director_issuer=:issuer and p.director_subject=:subject
               and p.source_sha256=:source and r.id=:render
               and r.project_id='11111111-1111-1111-1111-111111111111'::uuid
               and r.episode_id is null and r.composition_id=:composition and r.profile='REVIEW' and r.status='SUCCEEDED'
               and r.width=1920 and r.height=1080 and r.fps=30 and r.duration_in_frames=1133
               and r.input_props->>'expectedSourceCommit'=:commit and r.input_props->>'sourceSha256'=:source
               and r.input_props->>'shotKey'='SHOT01' and r.input_props->>'directorCpuApproved'='true'
               and r.video_object_key is not null and r.video_object_bytes between 1024 and 33554432
               and r.video_sha256 ~ '^[a-f0-9]{64}UUID packageId,String sourceCommit) {
        sourceCommit=approvedCommit;
        Selected value=selected(packageId);
        List<String> blockers=new ArrayList<>();
        if(value==null) {
            return new Readiness(false,"EP007","SHOT02",null,null,SOURCE_SHA,0,
                    Map.of(),sourceCommit,List.of("DIRECTOR_APPROVED_CURRENT_TAKE_MISSING"),
                    "Approve a current-revision SHOT02 Take in Voice Studio first.");
        }
        if(!NARRATION_SHA.equals(EpisodePackageValidator.sha256(value.narration())))blockers.add("LOCKED_NARRATION_CHANGED");
        if(!SOURCE_SHA.equals(value.sourceSha()))blockers.add("EP007_ORIGINAL_SOURCE_SHA_MISMATCH");
        if(!NARRATION_SHA.equals(value.spokenSha()))blockers.add("SELECTED_AUDIO_NARRATION_SHA_MISMATCH");
        if(value.unresolved())blockers.add("PAID_VOICE_REQUEST_IN_FLIGHT_OR_UNCERTAIN");
        if(value.duration()==null || value.duration().signum()<=0)
            blockers.add("MEASURED_TAKE_DURATION_MISSING");
        if(value.objectKey()==null || !value.objectKey().startsWith(MediaObjectStore.VOICE_PREFIX+"EP007/SHOT02/"))
            blockers.add("APPROVED_TAKE_PRIVATE_S3_MANIFEST_MISSING");
        if(previous(packageId)==null)blockers.add("DIRECTOR_LOCKED_SHOT01_V5_PREDECESSOR_NOT_VERIFIED");
        if(!storage.writable())blockers.add("P0_PRIVATE_VIDEO_STORAGE_NOT_WRITABLE");

        int frames=value.duration()==null?0:
                BREATH_FRAMES+(int)Math.ceil(value.duration().doubleValue()*FPS);
        if(frames<600 || frames>9000)
            blockers.add("MEASURED_DURATION_EXCEEDS_EP007_SHOT02_BOUND");
        Map<String,Integer> cues=alignedCues(value,frames,blockers);

        if(sourceCommit==null || !sourceCommit.matches("[a-f0-9]{40}")) {
            blockers.add("SHARED_WORKER_SOURCE_SHA_REQUIRED");
        }else{
            boolean workerReady=jdbc.sql("""
                    select exists(select 1 from episode_factory_worker_capability
                      where source_commit=:sha and build_checked=true
                        and last_heartbeat_at>now()-interval '120 seconds'
                        and bundled_scenes @> '["EP007-SHOT02"]'::jsonb)
                    """).param("sha",sourceCommit).query(Boolean.class).single();
            if(!workerReady)blockers.add("MATCHING_EP007_SCENE_NOT_PROVED_BY_SHARED_WORKER");
        }
        org.slf4j.LoggerFactory.getLogger(Ep007Shot02DirectorRenderService.class).info("EP007_SHOT02_READINESS package={} ready={} frames={} semanticCues={} blockers={} source={}",packageId,blockers.isEmpty(),frames,cues.size(),blockers,sourceCommit);
        return new Readiness(blockers.isEmpty(),"EP007","SHOT02",
                value.takeId().toString(),EpisodePackageValidator.sha256(value.narration()),
                SOURCE_SHA,frames,Map.copyOf(cues),sourceCommit,List.copyOf(blockers),
                blockers.isEmpty()?
                        "An explicit audited Director CPU approval can queue one SHOT02 REVIEW render.":
                        "Resolve blockers before requesting CPU. No automatic paid render.");
    }

    Map<String,Integer> alignedCues(Selected value,int frames,List<String> blockers) {
        var original=verifier.verify(value.narration(),value.storyJson(),value.alignmentJson(),value.duration());
        if(!original.verified()||!original.cues().stream().map(EpisodePackageCueTimingVerifier.CueTime::beatId).toList().equals(BEAT_IDS)){
            blockers.add("ORIGINAL_HEAR_SEE_CUES_NOT_VERIFIED");
            return Map.of();
        }
        try {
            String semanticStory=mapper.writeValueAsString(Map.of("visualBeats",SEMANTIC_ANCHORS));
            var aligned=verifier.verify(value.narration(),semanticStory,value.alignmentJson(),value.duration());
            if(!aligned.verified()||aligned.cues().size()!=SEMANTIC_ANCHORS.size()){
                blockers.add("SEMANTIC_PROVIDER_CUES_NOT_VERIFIED:"+aligned.failureCode());
                return Map.of();
            }
            Map<String,Integer> result=new LinkedHashMap<>();
            int previous=-1;
            for(int i=0;i<aligned.cues().size();i++){
                var cue=aligned.cues().get(i);
                int frame=(int)Math.round(cue.startSeconds()*FPS);
                if(!SEMANTIC_ANCHORS.get(i).get("beatId").equals(cue.beatId())||frame<=previous||frame>=frames)
                    blockers.add("SEMANTIC_CUE_ORDER_OR_BOUNDS");
                result.put(cue.beatId(),frame);
                previous=frame;
            }
            if(frames-result.get("S02_B09")<12)blockers.add("FINAL_QUESTION_WINDOW_INSUFFICIENT");
            return result;
        }catch(Exception invalid){
            blockers.add("SEMANTIC_CUE_VERIFICATION_FAILED");
            return Map.of();
        }
    }

    public Map<String,Object> latest(UUID packageId) {
        DirectorIdentity.Actor director=DirectorIdentity.requireDirector();
        UUID id=jdbc.sql("""
            select r.id from remotion_render r
             join episode_package_import p on p.id::text=r.input_props->>'packageId'
             where p.id=:packageId and p.director_issuer=:issuer and p.director_subject=:subject
              and p.episode_key='EP007' and r.composition_id=:composition and r.profile='REVIEW'
               and (r.input_props->>'expectedSourceCommit'=:sourceCommit or r.status in ('QUEUED','RUNNING'))
             order by r.created_at desc,r.id desc limit 1
            """).param("packageId",packageId).param("issuer",director.issuer())
            .param("subject",director.subject()).param("composition",COMPOSITION).param("sourceCommit",approvedCommit)
            .query(UUID.class).optional().orElse(null);
        return id==null?Map.of("status","EMPTY","compositionId",COMPOSITION):renders.render(id);
    }

    @org.springframework.transaction.annotation.Transactional(isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public Map<String,Object> queue(UUID packageId,CpuRequest request,UUID auditId){
        DirectorIdentity.requireDirector();
        if(auditId==null||request==null||request.requestId()==null
                ||!Boolean.TRUE.equals(request.confirmCpuRender())
                ||request.maximumFrames()<600 || request.maximumFrames()>9000
                ||request.expectedVoiceTakeId()==null
                ||request.expectedNarrationSha256()==null
                ||!request.expectedNarrationSha256().matches("[a-f0-9]{64}"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Audited, unique, explicitly approved Director CPU frame budget required.");
        Readiness ready=readiness(packageId,request.expectedSourceCommit());
        if(!ready.ready()||!Objects.equals(ready.expectedSourceCommit(),request.expectedSourceCommit())||ready.durationInFrames()>request.maximumFrames()
                ||!Objects.equals(ready.selectedTakeId(),request.expectedVoiceTakeId().toString())
                ||!Objects.equals(ready.narrationSha256(),request.expectedNarrationSha256()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Selected Director Take, original source, real cues, or CPU cap changed: "+
                    String.join(";",ready.blockers()));

        boolean alreadyQueued=jdbc.sql("""
                select exists(select 1 from remotion_render
                  where composition_id=:composition
                    and project_id='11111111-1111-1111-1111-111111111111'::uuid
                    and input_props->>'packageId'=:packageId
                    and input_props->>'voiceTakeId'=:take
                    and input_props->>'narrationSha256'=:narrationSha
                    and (status in ('QUEUED','RUNNING') or (status='SUCCEEDED' and input_props->>'expectedSourceCommit'=:sourceCommit)))
                """).param("composition",COMPOSITION)
                .param("packageId",packageId.toString()).param("take",ready.selectedTakeId())
                .param("narrationSha",ready.narrationSha256())
                .param("sourceCommit",request.expectedSourceCommit())
                .query(Boolean.class).single();
        if(alreadyQueued)throw new ResponseStatusException(HttpStatus.CONFLICT,
                "An EP007 SHOT02 job already exists for this approved Take and source revision. Inspect it; no duplicate CPU spend.");

        Map<String,Object> props=new LinkedHashMap<>();
        props.put("durationInFrames",ready.durationInFrames());
        props.put("sourceSha256",SOURCE_SHA);
        props.put("worldStartFrame",0);
        props.put("previewOnly",false);
        props.put("voiceTakeId",ready.selectedTakeId());
        props.put("scriptRevision",selected(packageId).revision());
        props.put("narrationSha256",ready.narrationSha256());
        props.put("cueFrames",ready.cueFrames());
        props.put("audioSha256",selected(packageId).audioSha());
        props.put("episodeKey","EP007");
        props.put("shotKey","SHOT02");
        props.put("expectedSourceCommit",request.expectedSourceCommit());
        props.put("packageId",packageId.toString());
        props.put("directorCpuApproved",true);
        props.put("renderRequestId",request.requestId().toString());
        Previous predecessor=previous(packageId);
        if(predecessor==null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Locked SHOT01 V5 predecessor missing.");
        props.put("previousRenderId",PREVIOUS_RENDER);
        props.put("previousSourceCommit",PREVIOUS_SOURCE);
        props.put("previousVideoSha256",predecessor.sha());
        props.put("previousFrameCount",PREVIOUS_FRAMES);
        props.put("previousLastEncodedFrame",PREVIOUS_FRAMES-1);
        return renders.ensureVerifiedEp007Shot02Preview(props);
    }

}

            """).param("packageId",packageId).param("issuer",actor.issuer()).param("subject",actor.subject())
              .param("source",SOURCE_SHA).param("render",UUID.fromString(PREVIOUS_RENDER))
              .param("composition",PREVIOUS_COMPOSITION).param("commit",PREVIOUS_SOURCE)
              .query((rs,n)->new Previous(rs.getString("video_sha256"))).optional().orElse(null);
    }

    public Readiness readiness(UUID packageId,String sourceCommit) {
        sourceCommit=approvedCommit;
        Selected value=selected(packageId);
        List<String> blockers=new ArrayList<>();
        if(value==null) {
            return new Readiness(false,"EP007","SHOT02",null,null,SOURCE_SHA,0,
                    Map.of(),sourceCommit,List.of("DIRECTOR_APPROVED_CURRENT_TAKE_MISSING"),
                    "Approve a current-revision SHOT02 Take in Voice Studio first.");
        }
        if(!NARRATION_SHA.equals(EpisodePackageValidator.sha256(value.narration())))blockers.add("LOCKED_NARRATION_CHANGED");
        if(!SOURCE_SHA.equals(value.sourceSha()))blockers.add("EP007_ORIGINAL_SOURCE_SHA_MISMATCH");
        if(!NARRATION_SHA.equals(value.spokenSha()))blockers.add("SELECTED_AUDIO_NARRATION_SHA_MISMATCH");
        if(value.unresolved())blockers.add("PAID_VOICE_REQUEST_IN_FLIGHT_OR_UNCERTAIN");
        if(value.duration()==null || value.duration().signum()<=0)
            blockers.add("MEASURED_TAKE_DURATION_MISSING");
        if(value.objectKey()==null || !value.objectKey().startsWith(MediaObjectStore.VOICE_PREFIX+"EP007/SHOT02/"))
            blockers.add("APPROVED_TAKE_PRIVATE_S3_MANIFEST_MISSING");
        if(!storage.writable())blockers.add("P0_PRIVATE_VIDEO_STORAGE_NOT_WRITABLE");

        int frames=value.duration()==null?0:
                BREATH_FRAMES+(int)Math.ceil(value.duration().doubleValue()*FPS);
        if(frames<600 || frames>9000)
            blockers.add("MEASURED_DURATION_EXCEEDS_EP007_SHOT02_BOUND");
        Map<String,Integer> cues=alignedCues(value,frames,blockers);

        if(sourceCommit==null || !sourceCommit.matches("[a-f0-9]{40}")) {
            blockers.add("SHARED_WORKER_SOURCE_SHA_REQUIRED");
        }else{
            boolean workerReady=jdbc.sql("""
                    select exists(select 1 from episode_factory_worker_capability
                      where source_commit=:sha and build_checked=true
                        and last_heartbeat_at>now()-interval '120 seconds'
                        and bundled_scenes @> '["EP007-SHOT02"]'::jsonb)
                    """).param("sha",sourceCommit).query(Boolean.class).single();
            if(!workerReady)blockers.add("MATCHING_EP007_SCENE_NOT_PROVED_BY_SHARED_WORKER");
        }
        org.slf4j.LoggerFactory.getLogger(Ep007Shot02DirectorRenderService.class).info("EP007_SHOT02_READINESS package={} ready={} frames={} semanticCues={} blockers={} source={}",packageId,blockers.isEmpty(),frames,cues.size(),blockers,sourceCommit);
        return new Readiness(blockers.isEmpty(),"EP007","SHOT02",
                value.takeId().toString(),EpisodePackageValidator.sha256(value.narration()),
                SOURCE_SHA,frames,Map.copyOf(cues),sourceCommit,List.copyOf(blockers),
                blockers.isEmpty()?
                        "An explicit audited Director CPU approval can queue one SHOT02 REVIEW render.":
                        "Resolve blockers before requesting CPU. No automatic paid render.");
    }

    Map<String,Integer> alignedCues(Selected value,int frames,List<String> blockers) {
        var original=verifier.verify(value.narration(),value.storyJson(),value.alignmentJson(),value.duration());
        if(!original.verified()||!original.cues().stream().map(EpisodePackageCueTimingVerifier.CueTime::beatId).toList().equals(BEAT_IDS)){
            blockers.add("ORIGINAL_HEAR_SEE_CUES_NOT_VERIFIED");
            return Map.of();
        }
        try {
            String semanticStory=mapper.writeValueAsString(Map.of("visualBeats",SEMANTIC_ANCHORS));
            var aligned=verifier.verify(value.narration(),semanticStory,value.alignmentJson(),value.duration());
            if(!aligned.verified()||aligned.cues().size()!=SEMANTIC_ANCHORS.size()){
                blockers.add("SEMANTIC_PROVIDER_CUES_NOT_VERIFIED:"+aligned.failureCode());
                return Map.of();
            }
            Map<String,Integer> result=new LinkedHashMap<>();
            int previous=-1;
            for(int i=0;i<aligned.cues().size();i++){
                var cue=aligned.cues().get(i);
                int frame=(int)Math.round(cue.startSeconds()*FPS);
                if(!SEMANTIC_ANCHORS.get(i).get("beatId").equals(cue.beatId())||frame<=previous||frame>=frames)
                    blockers.add("SEMANTIC_CUE_ORDER_OR_BOUNDS");
                result.put(cue.beatId(),frame);
                previous=frame;
            }
            if(frames-result.get("S02_B09")<24)blockers.add("CTA_WINDOW_INSUFFICIENT");
            return result;
        }catch(Exception invalid){
            blockers.add("SEMANTIC_CUE_VERIFICATION_FAILED");
            return Map.of();
        }
    }

    public Map<String,Object> latest(UUID packageId) {
        DirectorIdentity.Actor director=DirectorIdentity.requireDirector();
        UUID id=jdbc.sql("""
            select r.id from remotion_render r
             join episode_package_import p on p.id::text=r.input_props->>'packageId'
             where p.id=:packageId and p.director_issuer=:issuer and p.director_subject=:subject
              and p.episode_key='EP007' and r.composition_id=:composition and r.profile='REVIEW'
               and (r.input_props->>'expectedSourceCommit'=:sourceCommit or r.status in ('QUEUED','RUNNING'))
             order by r.created_at desc,r.id desc limit 1
            """).param("packageId",packageId).param("issuer",director.issuer())
            .param("subject",director.subject()).param("composition",COMPOSITION).param("sourceCommit",approvedCommit)
            .query(UUID.class).optional().orElse(null);
        return id==null?Map.of("status","EMPTY","compositionId",COMPOSITION):renders.render(id);
    }

    @org.springframework.transaction.annotation.Transactional(isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public Map<String,Object> queue(UUID packageId,CpuRequest request,UUID auditId){
        DirectorIdentity.requireDirector();
        if(auditId==null||request==null||request.requestId()==null
                ||!Boolean.TRUE.equals(request.confirmCpuRender())
                ||request.maximumFrames()<600 || request.maximumFrames()>9000
                ||request.expectedVoiceTakeId()==null
                ||request.expectedNarrationSha256()==null
                ||!request.expectedNarrationSha256().matches("[a-f0-9]{64}"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Audited, unique, explicitly approved Director CPU frame budget required.");
        Readiness ready=readiness(packageId,request.expectedSourceCommit());
        if(!ready.ready()||!Objects.equals(ready.expectedSourceCommit(),request.expectedSourceCommit())||ready.durationInFrames()>request.maximumFrames()
                ||!Objects.equals(ready.selectedTakeId(),request.expectedVoiceTakeId().toString())
                ||!Objects.equals(ready.narrationSha256(),request.expectedNarrationSha256()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Selected Director Take, original source, real cues, or CPU cap changed: "+
                    String.join(";",ready.blockers()));

        boolean alreadyQueued=jdbc.sql("""
                select exists(select 1 from remotion_render
                  where composition_id=:composition
                    and project_id='11111111-1111-1111-1111-111111111111'::uuid
                    and input_props->>'packageId'=:packageId
                    and input_props->>'voiceTakeId'=:take
                    and input_props->>'narrationSha256'=:narrationSha
                    and (status in ('QUEUED','RUNNING') or (status='SUCCEEDED' and input_props->>'expectedSourceCommit'=:sourceCommit)))
                """).param("composition",COMPOSITION)
                .param("packageId",packageId.toString()).param("take",ready.selectedTakeId())
                .param("narrationSha",ready.narrationSha256())
                .param("sourceCommit",request.expectedSourceCommit())
                .query(Boolean.class).single();
        if(alreadyQueued)throw new ResponseStatusException(HttpStatus.CONFLICT,
                "An EP007 SHOT02 job already exists for this approved Take and source revision. Inspect it; no duplicate CPU spend.");

        Map<String,Object> props=new LinkedHashMap<>();
        props.put("durationInFrames",ready.durationInFrames());
        props.put("sourceSha256",SOURCE_SHA);
        props.put("worldStartFrame",0);
        props.put("previewOnly",false);
        props.put("voiceTakeId",ready.selectedTakeId());
        props.put("scriptRevision",selected(packageId).revision());
        props.put("narrationSha256",ready.narrationSha256());
        props.put("cueFrames",ready.cueFrames());
        props.put("audioSha256",selected(packageId).audioSha());
        props.put("episodeKey","EP007");
        props.put("shotKey","SHOT02");
        props.put("expectedSourceCommit",request.expectedSourceCommit());
        props.put("packageId",packageId.toString());
        props.put("directorCpuApproved",true);
        props.put("renderRequestId",request.requestId().toString());
        return renders.ensureVerifiedEp007Shot02Preview(props);
    }

}
