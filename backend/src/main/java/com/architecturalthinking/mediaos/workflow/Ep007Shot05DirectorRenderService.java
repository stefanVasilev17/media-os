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
public class Ep007Shot05DirectorRenderService {
    public static final String DIRECTOR_LOCKED_SOURCE="b20d9386b269049c673ac2051236d3ccc13f55f8";
    public static final String COMPOSITION="EP007-SHOT05-RSA-SCALE-V1-VISUAL";
    public static final String SOURCE_SHA="7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104";
    public static final String PREVIOUS_SOURCE="bfefc24ac2831558f87392a5fb5f33345ca7b1ea";
    public static final String PREVIOUS_COMPOSITION="EP007-SHOT04-RSA-MATH-V1-VISUAL";
    public static final int FPS=30;
    public static final int BREATH_FRAMES=0;
    public static final String NARRATION_SHA="82d486de6defb103ec16a02f24eff005a549a31be1e6119264ce280c15453303";
    public static final List<String> BEAT_IDS=List.of("S05_B01","S05_B02","S05_B03","S05_B04","S05_B05","S05_B06","S05_B07","S05_B08","S05_B09");
    static final List<Map<String,String>> SEMANTIC_ANCHORS=List.of(
            Map.of("beatId","S05_B01","cueAnchor","two thousand and forty-eight bits long"),
            Map.of("beatId","S05_B02","cueAnchor","six hundred and seventeen digits"),
            Map.of("beatId","S05_B03","cueAnchor","not like guessing a short password"),
            Map.of("beatId","S05_B04","cueAnchor","enormous computational challenge"),
            Map.of("beatId","S05_B05","cueAnchor","calculation being impossible"),
            Map.of("beatId","S05_B06","cueAnchor","available methods and resources"),
            Map.of("beatId","S05_B07","cueAnchor","new discovery changed the cost"),
            Map.of("beatId","S05_B08","cueAnchor","The numbers would be the same"),
            Map.of("beatId","S05_B09","cueAnchor","Our ability to solve the problem would be different"));

    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final RemotionRenderController renders;
    private final MediaObjectStore storage;
    private final EpisodePackageCueTimingVerifier verifier;
    private final String approvedCommit;

    public Ep007Shot05DirectorRenderService(JdbcClient jdbc,ObjectMapper mapper,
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
                    and s.shot_key='SHOT05'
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

    record Previous(UUID id,String sha,int frames) {}
    private Previous previous(UUID packageId){
        var actor=DirectorIdentity.requireDirector();
        return jdbc.sql("""
            select r.id,r.video_sha256,r.duration_in_frames
              from remotion_render r join episode_package_import p on p.id::text=r.input_props->>'packageId'
             where p.id=:packageId and p.episode_key='EP007'
               and p.director_issuer=:issuer and p.director_subject=:subject
               and p.source_sha256=:source
               and r.project_id='11111111-1111-1111-1111-111111111111'::uuid
               and r.episode_id is null and r.composition_id=:composition and r.profile='REVIEW' and r.status='SUCCEEDED'
               and r.width=1920 and r.height=1080 and r.fps=30 and r.duration_in_frames between 600 and 9000
               and r.input_props->>'expectedSourceCommit'=:commit and r.input_props->>'sourceSha256'=:source
               and r.input_props->>'shotKey'='SHOT04' and r.input_props->>'directorCpuApproved'='true'
               and r.video_object_key is not null and r.video_object_bytes between 1024 and 33554432
               and r.video_sha256 ~ '^[a-f0-9]{64}$'
             order by r.finished_at desc nulls last,r.id desc limit 1
            """).param("packageId",packageId).param("issuer",actor.issuer()).param("subject",actor.subject())
              .param("source",SOURCE_SHA).param("composition",PREVIOUS_COMPOSITION).param("commit",PREVIOUS_SOURCE)
              .query((rs,n)->new Previous(rs.getObject("id",UUID.class),rs.getString("video_sha256"),rs.getInt("duration_in_frames"))).optional().orElse(null);
    }

    private boolean directorLocked(UUID packageId){
        var actor=DirectorIdentity.requireDirector();
        return jdbc.sql("""
            select exists(select 1 from remotion_render r join episode_package_import p on p.id::text=r.input_props->>'packageId'
                where p.id=:packageId and p.director_issuer=:issuer and p.director_subject=:subject
                and p.episode_key='EP007' and p.source_sha256=:source and r.composition_id=:composition and r.profile='REVIEW'
                and r.status='SUCCEEDED' and r.input_props->>'expectedSourceCommit'=:lockedSource
                and r.input_props->>'shotKey'='SHOT05' and r.input_props->>'directorCpuApproved'='true'
                and r.width=1920 and r.height=1080 and r.fps=30 and r.duration_in_frames between 600 and 9000
                and r.video_object_key is not null and r.video_object_bytes between 1024 and 33554432 and r.video_sha256 ~ '^[a-f0-9]{64}$')
            """).param("packageId",packageId).param("issuer",actor.issuer()).param("subject",actor.subject())
              .param("source",SOURCE_SHA).param("composition",COMPOSITION).param("lockedSource",DIRECTOR_LOCKED_SOURCE)
              .query(Boolean.class).single();
    }

    public Readiness readiness(UUID packageId,String sourceCommit) {
        sourceCommit=approvedCommit;
        Selected value=selected(packageId);
        List<String> blockers=new ArrayList<>();
        if(directorLocked(packageId))blockers.add("DIRECTOR_LOCKED_SHOT05_V2");
        if(value==null) {
            return new Readiness(false,"EP007","SHOT05",null,null,SOURCE_SHA,0,
                    Map.of(),sourceCommit,List.of("DIRECTOR_APPROVED_CURRENT_TAKE_MISSING"),
                    "Approve a current-revision SHOT05 Take in Voice Studio first.");
        }
        if(!NARRATION_SHA.equals(EpisodePackageValidator.sha256(value.narration())))blockers.add("LOCKED_NARRATION_CHANGED");
        if(!SOURCE_SHA.equals(value.sourceSha()))blockers.add("EP007_ORIGINAL_SOURCE_SHA_MISMATCH");
        if(!NARRATION_SHA.equals(value.spokenSha()))blockers.add("SELECTED_AUDIO_NARRATION_SHA_MISMATCH");
        if(value.unresolved())blockers.add("PAID_VOICE_REQUEST_IN_FLIGHT_OR_UNCERTAIN");
        if(value.duration()==null || value.duration().signum()<=0)
            blockers.add("MEASURED_TAKE_DURATION_MISSING");
        if(value.objectKey()==null || !value.objectKey().startsWith(MediaObjectStore.VOICE_PREFIX+"EP007/SHOT05/"))
            blockers.add("APPROVED_TAKE_PRIVATE_S3_MANIFEST_MISSING");
        if(previous(packageId)==null)blockers.add("DIRECTOR_LOCKED_SHOT04_V4_PREDECESSOR_NOT_VERIFIED");
        if(!storage.writable())blockers.add("P0_PRIVATE_VIDEO_STORAGE_NOT_WRITABLE");

        int frames=value.duration()==null?0:
                BREATH_FRAMES+(int)Math.ceil(value.duration().doubleValue()*FPS);
        if(frames<600 || frames>9000)
            blockers.add("MEASURED_DURATION_EXCEEDS_EP007_SHOT05_BOUND");
        Map<String,Integer> cues=alignedCues(value,frames,blockers);

        if(sourceCommit==null || !sourceCommit.matches("[a-f0-9]{40}")) {
            blockers.add("SHARED_WORKER_SOURCE_SHA_REQUIRED");
        }else{
            boolean workerReady=jdbc.sql("""
                    select exists(select 1 from episode_factory_worker_capability
                      where source_commit=:sha and build_checked=true
                        and last_heartbeat_at>now()-interval '120 seconds'
                        and bundled_scenes @> '["EP007-SHOT05"]'::jsonb)
                    """).param("sha",sourceCommit).query(Boolean.class).single();
            if(!workerReady)blockers.add("MATCHING_EP007_SCENE_NOT_PROVED_BY_SHARED_WORKER");
        }
        org.slf4j.LoggerFactory.getLogger(Ep007Shot05DirectorRenderService.class).info("EP007_SHOT05_READINESS package={} ready={} frames={} semanticCues={} blockers={} source={}",packageId,blockers.isEmpty(),frames,cues.size(),blockers,sourceCommit);
        return new Readiness(blockers.isEmpty(),"EP007","SHOT05",
                value.takeId().toString(),EpisodePackageValidator.sha256(value.narration()),
                SOURCE_SHA,frames,Map.copyOf(cues),sourceCommit,List.copyOf(blockers),
                blockers.isEmpty()?
                        "An explicit audited Director CPU approval can queue one SHOT05 REVIEW render.":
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
            if(frames-result.get("S05_B09")<12)blockers.add("FINAL_CONTRAST_WINDOW_INSUFFICIENT");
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
               and (r.input_props->>'expectedSourceCommit'=:sourceCommit or r.status in ('QUEUED','RUNNING')
                    or (r.input_props->>'expectedSourceCommit'=:lockedSource and r.status='SUCCEEDED'
                        and r.video_object_key is not null and r.video_sha256 ~ '^[a-f0-9]{64}$'))
             order by (r.input_props->>'expectedSourceCommit'=:lockedSource and r.status='SUCCEEDED') desc nulls last,r.created_at desc,r.id desc limit 1
            """).param("packageId",packageId).param("issuer",director.issuer())
            .param("subject",director.subject()).param("composition",COMPOSITION).param("sourceCommit",approvedCommit).param("lockedSource",DIRECTOR_LOCKED_SOURCE)
            .query(UUID.class).optional().orElse(null);
        return id==null?Map.of("status","EMPTY","compositionId",COMPOSITION):renders.render(id);
    }

    @org.springframework.transaction.annotation.Transactional(isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public Map<String,Object> queue(UUID packageId,CpuRequest request,UUID auditId){
        DirectorIdentity.requireDirector();
        if(directorLocked(packageId))throw new ResponseStatusException(HttpStatus.CONFLICT,"Director LOCKED EP007 SHOT05 V2. No new render allowed.");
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
                "An EP007 SHOT05 job already exists for this approved Take and source revision. Inspect it; no duplicate CPU spend.");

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
        props.put("shotKey","SHOT05");
        props.put("expectedSourceCommit",request.expectedSourceCommit());
        props.put("packageId",packageId.toString());
        props.put("directorCpuApproved",true);
        props.put("renderRequestId",request.requestId().toString());
        Previous predecessor=previous(packageId);
        if(predecessor==null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Locked SHOT04 V4 predecessor missing.");
        props.put("previousRenderId",predecessor.id().toString());
        props.put("previousSourceCommit",PREVIOUS_SOURCE);
        props.put("previousVideoSha256",predecessor.sha());
        props.put("previousFrameCount",predecessor.frames());
        props.put("previousLastEncodedFrame",predecessor.frames()-1);
        return renders.ensureVerifiedEp007Shot05Preview(props);
    }

}
