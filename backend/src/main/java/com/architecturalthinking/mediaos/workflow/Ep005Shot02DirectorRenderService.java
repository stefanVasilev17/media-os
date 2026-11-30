package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.RemotionRenderController;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class Ep005Shot02DirectorRenderService {
    public static final String COMPOSITION="EP005-SHOT02-ENGINEERING-TIME-V1-VISUAL";
    public static final String SOURCE_SHA="778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f";
    public static final int FPS=30;
    public static final int BREATH_FRAMES=0;
    public static final String PREVIOUS_RENDER="9e9acdd9-7250-4bfe-85b9-7dbd880de694";
    public static final String PREVIOUS_SOURCE="ef7e1167b4ed00ad551c92fa502be79664ec0e6f";
    public static final String PREVIOUS_COMPOSITION="EP005-SHOT01-GTA-TRAFFIC-SHOCK-V1-VISUAL";
    public static final int PREVIOUS_FRAMES=1675;
    public static final String NARRATION_SHA="c59c9653840d1936713105ee23a067890c50ce1fa704bafe6edd6db388b518c9";
    private static final int TERM_MIN_FRAMES=(int)Math.ceil(Math.max(5.5,1.8+14/2.6)*FPS);
    private static final Pattern SPOKEN_PAUSE_TAG=Pattern.compile("\\[(?:long\\s+)?pause\\]",Pattern.CASE_INSENSITIVE);
    public static final List<String> BEAT_IDS=List.of(
            "SHOT02_B01","SHOT02_B02","SHOT02_B03","SHOT02_B04",
            "SHOT02_B05","SHOT02_B06","SHOT02_B07","SHOT02_B08");

    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final RemotionRenderController renders;
    private final MediaObjectStore storage;
    private final EpisodePackageCueTimingVerifier verifier;
    private final String approvedCommit,assetSha;

    public Ep005Shot02DirectorRenderService(JdbcClient jdbc,ObjectMapper mapper,
            RemotionRenderController renders,MediaObjectStore storage,EpisodePackageCueTimingVerifier verifier,
            @org.springframework.beans.factory.annotation.Value("${MEDIA_OS_EP005_APPROVED_WORKER_COMMIT:}") String approvedCommit,
            @org.springframework.beans.factory.annotation.Value("${MEDIA_OS_EP005_LOGO_SHA256:}") String assetSha){
        this.jdbc=jdbc;this.mapper=mapper;this.renders=renders;this.storage=storage;this.verifier=verifier;this.approvedCommit=approvedCommit;this.assetSha=assetSha;
    }

    public record CpuRequest(UUID requestId,String expectedNarrationSha256,
            String expectedSourceCommit,UUID expectedVoiceTakeId,
            int maximumFrames,Boolean confirmCpuRender) {}

    public record Readiness(boolean ready,String episodeKey,String shotKey,
            String selectedTakeId,String narrationSha256,
            String sourceSha256,int durationInFrames,
            Map<String,Integer> cueFrames,int termStartFrame,String expectedSourceCommit,
            List<String> blockers,String nextAction) {}

    static boolean isVerifiedSlowNaturalDelivery(String delivery) {
        return SlowNaturalVoicePrompt.DELIVERY_MODE.equals(delivery);
    }

    record Selected(String sourceSha,String storyJson,int revision,String narration,
                    UUID takeId,String delivery,String alignmentJson,
                    BigDecimal duration,String objectKey) {}

    private Selected selected(UUID packageId){
        DirectorIdentity.Actor director=DirectorIdentity.requireDirector();
        return jdbc.sql("""
                select p.source_sha256,s.original_visual_story::text as story,
                       r.revision,r.narration,t.id as take_id,
                       t.generated_alignment->>'mediaos_delivery_mode' as delivery,
                       t.generated_alignment::text as alignment,
                       t.duration_seconds,t.audio_object_key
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
                 where p.id=:packageId and p.episode_key='EP005'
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
                        rs.getBigDecimal("duration_seconds"),rs.getString("audio_object_key")))
                .optional().orElse(null);
    }

    record Previous(String sha,String props) {}
    private Previous previous(UUID packageId){
        var actor=DirectorIdentity.requireDirector();
        return jdbc.sql("""
            select r.video_sha256,r.input_props::text as props
              from remotion_render r join episode_package_import p
                on p.id::text=r.input_props->>'packageId'
             where p.id=:packageId and p.episode_key='EP005'
               and p.director_issuer=:issuer and p.director_subject=:subject
               and p.source_sha256=:source
               and r.id=:render and r.project_id='11111111-1111-1111-1111-111111111111'::uuid
               and r.composition_id=:composition and r.profile='REVIEW' and r.status='SUCCEEDED'
               and r.width=1920 and r.height=1080 and r.fps=30 and r.duration_in_frames=1675
               and r.input_props->>'expectedSourceCommit'=:commit
               and r.input_props->>'sourceSha256'=:source
               and r.input_props->>'shotKey'='SHOT01' and r.input_props->>'directorCpuApproved'='true'
               and r.input_props->>'assetSha256'=:logo
               and r.video_object_key is not null and r.video_object_bytes between 1024 and 33554432
               and r.video_sha256 ~ '^[a-f0-9]{64}
        sourceCommit=approvedCommit;
        Selected value=selected(packageId);
        List<String> blockers=new ArrayList<>();
        if(value==null) {
            return new Readiness(false,"EP005","SHOT02",null,null,SOURCE_SHA,0,
                    Map.of(),0,sourceCommit,List.of("DIRECTOR_APPROVED_CURRENT_TAKE_MISSING"),
                    "Approve a current-revision SHOT02 Take in Voice Studio first.");
        }
        if(!NARRATION_SHA.equals(EpisodePackageValidator.sha256(value.narration())))blockers.add("LOCKED_NARRATION_CHANGED");
        if(assetSha==null||!assetSha.matches("[a-f0-9]{64}"))blockers.add("OFFICIAL_LOGO_BUILD_RECEIPT_REQUIRED");
        if(!SOURCE_SHA.equals(value.sourceSha()))blockers.add("EP005_ORIGINAL_SOURCE_SHA_MISMATCH");
        if(!isVerifiedSlowNaturalDelivery(value.delivery()))
            blockers.add("SELECTED_TAKE_IS_NOT_SLOW_NATURAL");
        if(value.duration()==null || value.duration().signum()<=0)
            blockers.add("MEASURED_TAKE_DURATION_MISSING");
        if(value.objectKey()==null || !value.objectKey().startsWith(MediaObjectStore.VOICE_PREFIX))
            blockers.add("APPROVED_TAKE_PRIVATE_S3_MANIFEST_MISSING");
        if(previous(packageId)==null)blockers.add("DIRECTOR_LOCKED_SHOT01_V3_PREDECESSOR_NOT_VERIFIED");
        if(!storage.writable())blockers.add("P0_PRIVATE_VIDEO_STORAGE_NOT_WRITABLE");

        int frames=value.duration()==null?0:
                BREATH_FRAMES+(int)Math.ceil(value.duration().doubleValue()*FPS)+45;
        if(frames<600 || frames>9000)
            blockers.add("MEASURED_DURATION_EXCEEDS_EP005_SHOT02_BOUND");
        Map<String,Integer> cues=new LinkedHashMap<>();
        int termStart=0;
        var timing=verifier.verify(value.narration(),value.storyJson(),value.alignmentJson(),value.duration());
        if(!timing.verified()||timing.cues().size()!=8)blockers.add("REAL_PROVIDER_CUES_NOT_VERIFIED: "+timing.failureCode());
        else{
            int prior=-1;
            for(int i=0;i<8;i++){
                var cue=timing.cues().get(i);
                int frame=(int)Math.round(cue.startSeconds()*FPS);
                if(!BEAT_IDS.get(i).equals(cue.beatId())||frame<=prior||frame>=frames-15)
                    blockers.add("CUE_ORDER_OR_BOUNDS");
                cues.put(cue.beatId(),frame);
                prior=frame;
            }
            if(cues.keySet().containsAll(BEAT_IDS)){
                termStart=cues.get("SHOT02_B07");
                if(cues.get("SHOT02_B08")-termStart<TERM_MIN_FRAMES)blockers.add("TERM_READING_WINDOW_INSUFFICIENT");
            }
        }

        if(sourceCommit==null || !sourceCommit.matches("[a-f0-9]{40}")) {
            blockers.add("SHARED_WORKER_SOURCE_SHA_REQUIRED");
        }else{
            boolean workerReady=jdbc.sql("""
                    select exists(select 1 from episode_factory_worker_capability
                      where source_commit=:sha and build_checked=true
                        and last_heartbeat_at>now()-interval '120 seconds'
                        and bundled_scenes @> '["EP005-SHOT02"]'::jsonb)
                    """).param("sha",sourceCommit).query(Boolean.class).single();
            if(!workerReady)blockers.add("MATCHING_EP005_SCENE_NOT_PROVED_BY_SHARED_WORKER");
        }
        return new Readiness(blockers.isEmpty(),"EP005","SHOT02",
                value.takeId().toString(),EpisodePackageValidator.sha256(value.narration()),
                SOURCE_SHA,frames,Map.copyOf(cues),termStart,sourceCommit,List.copyOf(blockers),
                blockers.isEmpty()?
                        "An explicit audited Director CPU approval can queue one SHOT02 REVIEW render.":
                        "Resolve blockers before requesting CPU. No automatic paid render.");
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
                    and input_props->>'voiceTakeId'=:take
                    and input_props->>'narrationSha256'=:narrationSha
                    and input_props->>'expectedSourceCommit'=:sourceCommit
                    and status in ('QUEUED','RUNNING','SUCCEEDED'))
                """).param("composition",COMPOSITION)
                .param("take",ready.selectedTakeId())
                .param("narrationSha",ready.narrationSha256())
                .param("sourceCommit",request.expectedSourceCommit())
                .query(Boolean.class).single();
        if(alreadyQueued)throw new ResponseStatusException(HttpStatus.CONFLICT,
                "An EP005 SHOT02 job already exists for this approved Take and source revision. Inspect it; no duplicate CPU spend.");

        Map<String,Object> props=new LinkedHashMap<>();
        props.put("durationInFrames",ready.durationInFrames());
        props.put("sourceSha256",SOURCE_SHA);
        props.put("worldStartFrame",0);
        props.put("previewOnly",false);
        props.put("voiceTakeId",ready.selectedTakeId());
        props.put("scriptRevision",selected(packageId).revision());
        props.put("narrationSha256",ready.narrationSha256());
        props.put("cueFrames",ready.cueFrames());
        props.put("termStartFrame",ready.termStartFrame());
        props.put("assetSha256",assetSha);
        props.put("episodeKey","EP005");
        props.put("shotKey","SHOT02");
        props.put("expectedSourceCommit",request.expectedSourceCommit());
        props.put("packageId",packageId.toString());
        props.put("directorCpuApproved",true);
        props.put("renderRequestId",request.requestId().toString());
        Previous predecessor=previous(packageId);
        if(predecessor==null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Locked SHOT01 V3 predecessor missing.");
        try{
            JsonNode prior=mapper.readTree(predecessor.props());
            Map<String,Object> previousProps=new LinkedHashMap<>();
            for(String field:List.of("durationInFrames","cueFrames","termStartFrame","previewOnly","directorCpuApproved","voiceTakeId","expectedSourceCommit","sourceSha256","assetSha256")){
                if(!prior.hasNonNull(field))throw new IllegalArgumentException("Missing predecessor prop "+field);
                previousProps.put(field,prior.get(field));
            }
            props.put("previousProps",previousProps);
        }catch(Exception invalid){throw new ResponseStatusException(HttpStatus.CONFLICT,"Locked SHOT01 input props are invalid.");}
        props.put("previousRenderId",PREVIOUS_RENDER);
        props.put("previousSourceCommit",PREVIOUS_SOURCE);
        props.put("previousVideoSha256",predecessor.sha());
        props.put("previousFrameCount",PREVIOUS_FRAMES);
        props.put("previousLastEncodedFrame",PREVIOUS_FRAMES-1);
        return renders.ensureVerifiedEp005Shot02Preview(props);
    }

}

            """).param("packageId",packageId).param("issuer",actor.issuer()).param("subject",actor.subject())
              .param("source",SOURCE_SHA).param("render",UUID.fromString(PREVIOUS_RENDER))
              .param("composition",PREVIOUS_COMPOSITION).param("commit",PREVIOUS_SOURCE).param("logo",assetSha)
              .query((rs,n)->new Previous(rs.getString("video_sha256"),rs.getString("props")))
              .optional().orElse(null);
    }
    public Readiness readiness(UUID packageId,String sourceCommit) {
        sourceCommit=approvedCommit;
        Selected value=selected(packageId);
        List<String> blockers=new ArrayList<>();
        if(value==null) {
            return new Readiness(false,"EP005","SHOT02",null,null,SOURCE_SHA,0,
                    Map.of(),0,sourceCommit,List.of("DIRECTOR_APPROVED_CURRENT_TAKE_MISSING"),
                    "Approve a current-revision SHOT02 Take in Voice Studio first.");
        }
        if(!NARRATION_SHA.equals(EpisodePackageValidator.sha256(value.narration())))blockers.add("LOCKED_NARRATION_CHANGED");
        if(assetSha==null||!assetSha.matches("[a-f0-9]{64}"))blockers.add("OFFICIAL_LOGO_BUILD_RECEIPT_REQUIRED");
        if(!SOURCE_SHA.equals(value.sourceSha()))blockers.add("EP005_ORIGINAL_SOURCE_SHA_MISMATCH");
        if(!isVerifiedSlowNaturalDelivery(value.delivery()))
            blockers.add("SELECTED_TAKE_IS_NOT_SLOW_NATURAL");
        if(value.duration()==null || value.duration().signum()<=0)
            blockers.add("MEASURED_TAKE_DURATION_MISSING");
        if(value.objectKey()==null || !value.objectKey().startsWith(MediaObjectStore.VOICE_PREFIX))
            blockers.add("APPROVED_TAKE_PRIVATE_S3_MANIFEST_MISSING");
        if(!storage.writable())blockers.add("P0_PRIVATE_VIDEO_STORAGE_NOT_WRITABLE");

        int frames=value.duration()==null?0:
                BREATH_FRAMES+(int)Math.ceil(value.duration().doubleValue()*FPS)+45;
        if(frames<600 || frames>9000)
            blockers.add("MEASURED_DURATION_EXCEEDS_EP005_SHOT02_BOUND");
        Map<String,Integer> cues=new LinkedHashMap<>();
        int termStart=0;
        var timing=verifier.verify(value.narration(),value.storyJson(),value.alignmentJson(),value.duration());
        if(!timing.verified()||timing.cues().size()!=8)blockers.add("REAL_PROVIDER_CUES_NOT_VERIFIED: "+timing.failureCode());
        else{
            int prior=-1;
            for(int i=0;i<8;i++){
                var cue=timing.cues().get(i);
                int frame=(int)Math.round(cue.startSeconds()*FPS);
                if(!BEAT_IDS.get(i).equals(cue.beatId())||frame<=prior||frame>=frames-15)
                    blockers.add("CUE_ORDER_OR_BOUNDS");
                cues.put(cue.beatId(),frame);
                prior=frame;
            }
            if(cues.keySet().containsAll(BEAT_IDS)){
                termStart=Math.max(cues.get("SHOT02_B02")+45,(int)Math.ceil(timing.cues().get(1).endSeconds()*FPS));
                if(cues.get("SHOT02_B04")-termStart<TERM_MIN_FRAMES)blockers.add("TERM_READING_WINDOW_INSUFFICIENT");
            }
        }

        if(sourceCommit==null || !sourceCommit.matches("[a-f0-9]{40}")) {
            blockers.add("SHARED_WORKER_SOURCE_SHA_REQUIRED");
        }else{
            boolean workerReady=jdbc.sql("""
                    select exists(select 1 from episode_factory_worker_capability
                      where source_commit=:sha and build_checked=true
                        and last_heartbeat_at>now()-interval '120 seconds'
                        and bundled_scenes @> '["EP005-SHOT02"]'::jsonb)
                    """).param("sha",sourceCommit).query(Boolean.class).single();
            if(!workerReady)blockers.add("MATCHING_EP005_SCENE_NOT_PROVED_BY_SHARED_WORKER");
        }
        return new Readiness(blockers.isEmpty(),"EP005","SHOT02",
                value.takeId().toString(),EpisodePackageValidator.sha256(value.narration()),
                SOURCE_SHA,frames,Map.copyOf(cues),termStart,sourceCommit,List.copyOf(blockers),
                blockers.isEmpty()?
                        "An explicit audited Director CPU approval can queue one SHOT02 REVIEW render.":
                        "Resolve blockers before requesting CPU. No automatic paid render.");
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
                    and input_props->>'voiceTakeId'=:take
                    and input_props->>'narrationSha256'=:narrationSha
                    and input_props->>'expectedSourceCommit'=:sourceCommit
                    and status in ('QUEUED','RUNNING','SUCCEEDED'))
                """).param("composition",COMPOSITION)
                .param("take",ready.selectedTakeId())
                .param("narrationSha",ready.narrationSha256())
                .param("sourceCommit",request.expectedSourceCommit())
                .query(Boolean.class).single();
        if(alreadyQueued)throw new ResponseStatusException(HttpStatus.CONFLICT,
                "An EP005 SHOT02 job already exists for this approved Take and source revision. Inspect it; no duplicate CPU spend.");

        Map<String,Object> props=new LinkedHashMap<>();
        props.put("durationInFrames",ready.durationInFrames());
        props.put("sourceSha256",SOURCE_SHA);
        props.put("worldStartFrame",0);
        props.put("previewOnly",false);
        props.put("voiceTakeId",ready.selectedTakeId());
        props.put("scriptRevision",selected(packageId).revision());
        props.put("narrationSha256",ready.narrationSha256());
        props.put("cueFrames",ready.cueFrames());
        props.put("termStartFrame",ready.termStartFrame());
        props.put("assetSha256",assetSha);
        props.put("episodeKey","EP005");
        props.put("shotKey","SHOT02");
        props.put("expectedSourceCommit",request.expectedSourceCommit());
        props.put("packageId",packageId.toString());
        props.put("directorCpuApproved",true);
        props.put("renderRequestId",request.requestId().toString());
        return renders.ensureVerifiedEp005Shot02Preview(props);
    }

}
