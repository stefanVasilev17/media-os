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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class Ep005Shot08DirectorRenderService {
    public static final String COMPOSITION="EP005-SHOT08-MULTI-REGION-RELEASE-V1-VISUAL";
    public static final String SOURCE_SHA="778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f";
    public static final int FPS=30;
    public static final int BREATH_FRAMES=0;
    public static final String PREVIOUS_RENDER="c53ac399-d60b-4a1c-aa2e-429c06fd6688";
    public static final String PREVIOUS_SOURCE="ae4d3cfabad2c6e813b044b1bd4bf3a3c23473f1";
    public static final String PREVIOUS_COMPOSITION="EP005-SHOT07-DOWNLOADING-IN-PIECES-V1-VISUAL";
    public static final int PREVIOUS_FRAMES=1730;
    public static final String NARRATION_WHITESPACE_SHA="584c8429c870e019339c2f11df5111a7a3fe1790660fea38a0a837b3e2f0b93e";
    private static final int MRAP_MIN=204,REPLICATION_MIN=174;
    static final List<String> EDITORIAL_ANCHORS=List.of(
            "So far, our origin has looked like one storage system",
            "S3 Multi-Region Access Point",
            "It allows requests to reach storage in different regions through one endpoint",
            "Imagine version one point one is uploaded in Region A",
            "Regions B and C still have the older release",
            "A global address does not magically copy the new files",
            "Replication is a separate process",
            "we store each version under its own identity",
            "copy the required objects",
            "check that the regions we plan to use are ready",
            "Only then do we publish the new manifest",
            "Routing decides where to send the request",
            "Release readiness decides whether the right data is there");
    static final List<String> BEAT_IDS=java.util.stream.IntStream.rangeClosed(1,13)
            .mapToObj(i->String.format(java.util.Locale.ROOT,"SHOT08_E%02d",i)).toList();

    static boolean matchesDirectorNarration(String narration){
        return narration!=null && NARRATION_WHITESPACE_SHA.equals(EpisodePackageValidator.sha256(narration.replaceAll("\\s+"," ").trim()));
    }
    private String editorialStory(){
        var story=mapper.createObjectNode();
        var beats=story.putArray("visualBeats");
        for(int i=0;i<EDITORIAL_ANCHORS.size();i++){
            var beat=beats.addObject();
            beat.put("beatId",BEAT_IDS.get(i));
            beat.put("cueAnchor",EDITORIAL_ANCHORS.get(i));
        }
        return story.toString();
    }

    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final RemotionRenderController renders;
    private final MediaObjectStore storage;
    private final EpisodePackageCueTimingVerifier verifier;
    private final String approvedCommit,assetSha;
    private static final UUID AUDIT_PACKAGE=UUID.fromString("b6a83708-8549-4ff9-8091-ffabccfc2f4a");
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(Ep005Shot08DirectorRenderService.class);
    private final java.util.concurrent.atomic.AtomicBoolean auditDone=new java.util.concurrent.atomic.AtomicBoolean();
    private final java.util.concurrent.atomic.AtomicInteger auditAttempts=new java.util.concurrent.atomic.AtomicInteger();

    public Ep005Shot08DirectorRenderService(JdbcClient jdbc,ObjectMapper mapper,
            RemotionRenderController renders,MediaObjectStore storage,EpisodePackageCueTimingVerifier verifier,
            @org.springframework.beans.factory.annotation.Value("${MEDIA_OS_EP005_SHOT08_APPROVED_WORKER_COMMIT:}") String approvedCommit,
            @org.springframework.beans.factory.annotation.Value("${MEDIA_OS_EP005_LOGO_SHA256:}") String assetSha){
        this.jdbc=jdbc;this.mapper=mapper;this.renders=renders;this.storage=storage;this.verifier=verifier;this.approvedCommit=approvedCommit;this.assetSha=assetSha;
    }

    public record CpuRequest(UUID requestId,String expectedNarrationSha256,
            String expectedSourceCommit,UUID expectedVoiceTakeId,
            int maximumFrames,Boolean confirmCpuRender) {}

    public record Readiness(boolean ready,String episodeKey,String shotKey,
            String selectedTakeId,String narrationSha256,
            String sourceSha256,int durationInFrames,
            Map<String,Integer> cueFrames,String expectedSourceCommit,
            List<String> blockers,String nextAction) {}

    static boolean isVerifiedSlowNaturalDelivery(String delivery) {
        return SlowNaturalVoicePrompt.DELIVERY_MODE.equals(delivery);
    }

    record Selected(String sourceSha,String storyJson,String originalNarration,int revision,String narration,
                    UUID takeId,String delivery,String alignmentJson,
                    BigDecimal duration,String objectKey) {}

    private Selected selected(UUID packageId){
        DirectorIdentity.Actor director=DirectorIdentity.requireDirector();
        return selectedOwned(packageId,director.issuer(),director.subject());
    }

    private Selected selectedOwned(UUID packageId,String issuer,String subject){
        return jdbc.sql("""
                select p.source_sha256,s.original_visual_story::text as story,s.original_narration,
                       r.revision,r.narration,t.id as take_id,
                       t.generated_alignment->>'mediaos_delivery_mode' as delivery,
                       t.generated_alignment::text as alignment,
                       t.duration_seconds,t.audio_object_key
                  from episode_package_import p
                  join episode_package_shot s on s.package_id=p.id
                    and s.shot_key='SHOT08'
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
                .param("packageId",packageId).param("issuer",issuer)
                .param("subject",subject)
                .query((rs,row)->new Selected(rs.getString("source_sha256"),
                        rs.getString("story"),rs.getString("original_narration"),rs.getInt("revision"),
                        rs.getString("narration"),
                        rs.getObject("take_id",UUID.class),
                        rs.getString("delivery"),rs.getString("alignment"),
                        rs.getBigDecimal("duration_seconds"),rs.getString("audio_object_key")))
                .optional().orElse(null);
    }

    record Previous(String sha,String props) {}
    private Previous previous(UUID packageId){
        var actor=DirectorIdentity.requireDirector();
        return previousOwned(packageId,actor.issuer(),actor.subject());
    }

    private Previous previousOwned(UUID packageId,String issuer,String subject){
        return jdbc.sql("""
            select r.video_sha256,r.input_props::text as props
              from remotion_render r join episode_package_import p
                on p.id::text=r.input_props->>'packageId'
             where p.id=:packageId and p.episode_key='EP005'
               and p.director_issuer=:issuer and p.director_subject=:subject
               and p.source_sha256=:source
               and r.id=:render and r.project_id='11111111-1111-1111-1111-111111111111'::uuid
               and r.composition_id=:composition and r.profile='REVIEW' and r.status='SUCCEEDED'
               and r.width=1920 and r.height=1080 and r.fps=30 and r.duration_in_frames=1730
               and r.input_props->>'expectedSourceCommit'=:commit
               and r.input_props->>'sourceSha256'=:source
               and r.input_props->>'shotKey'='SHOT07' and r.input_props->>'directorCpuApproved'='true'
               and r.input_props->>'assetSha256'=:logo
               and r.video_object_key is not null and r.video_object_bytes=6405303
               and r.video_sha256 ~ '^[a-f0-9]{64}$'
            """).param("packageId",packageId).param("issuer",issuer).param("subject",subject)
              .param("source",SOURCE_SHA).param("render",UUID.fromString(PREVIOUS_RENDER))
              .param("composition",PREVIOUS_COMPOSITION).param("commit",PREVIOUS_SOURCE).param("logo",assetSha)
              .query((rs,n)->new Previous(rs.getString("video_sha256"),rs.getString("props")))
              .optional().orElse(null);
    }
    public Readiness readiness(UUID packageId,String sourceCommit) {
        var actor=DirectorIdentity.requireDirector();
        return readinessOwned(packageId,actor.issuer(),actor.subject());
    }

    private Readiness readinessOwned(UUID packageId,String issuer,String subject) {
        String sourceCommit=approvedCommit;
        Selected value=selectedOwned(packageId,issuer,subject);
        List<String> blockers=new ArrayList<>();
        if(value==null) {
            return new Readiness(false,"EP005","SHOT08",null,null,SOURCE_SHA,0,
                    Map.of(),sourceCommit,List.of("DIRECTOR_APPROVED_CURRENT_TAKE_MISSING"),
                    "Approve a current-revision SHOT08 Take in Voice Studio first.");
        }
        if(!matchesDirectorNarration(value.originalNarration())||!matchesDirectorNarration(value.narration()))blockers.add("DIRECTOR_SUPPLIED_NARRATION_FINGERPRINT_MISMATCH");
        if(assetSha==null||!assetSha.matches("[a-f0-9]{64}"))blockers.add("OFFICIAL_LOGO_BUILD_RECEIPT_REQUIRED");
        if(!SOURCE_SHA.equals(value.sourceSha()))blockers.add("EP005_ORIGINAL_SOURCE_SHA_MISMATCH");
        if(!isVerifiedSlowNaturalDelivery(value.delivery()))
            blockers.add("SELECTED_TAKE_IS_NOT_SLOW_NATURAL");
        if(value.duration()==null || value.duration().signum()<=0)
            blockers.add("MEASURED_TAKE_DURATION_MISSING");
        if(value.objectKey()==null || !value.objectKey().startsWith(MediaObjectStore.VOICE_PREFIX))
            blockers.add("APPROVED_TAKE_PRIVATE_S3_MANIFEST_MISSING");
        if(previousOwned(packageId,issuer,subject)==null)blockers.add("DIRECTOR_LOCKED_SHOT07_V2_PREDECESSOR_NOT_VERIFIED");
        if(!storage.writable())blockers.add("P0_PRIVATE_VIDEO_STORAGE_NOT_WRITABLE");

        int frames=value.duration()==null?0:
                BREATH_FRAMES+(int)Math.ceil(value.duration().doubleValue()*FPS)+45;
        if(frames<600 || frames>9000)
            blockers.add("MEASURED_DURATION_EXCEEDS_EP005_SHOT08_BOUND");
        Map<String,Integer> cues=new LinkedHashMap<>();
        var original=verifier.verify(value.narration(),value.storyJson(),value.alignmentJson(),value.duration());
        if(!original.verified())blockers.add("ORIGINAL_IMPORTED_CUES_NOT_VERIFIED: "+original.failureCode());
        var timing=verifier.verify(value.narration(),editorialStory(),value.alignmentJson(),value.duration());
        if(!timing.verified()||timing.cues().size()!=BEAT_IDS.size())blockers.add("SHOT08_REAL_EDITORIAL_CUES_NOT_VERIFIED: "+timing.failureCode());
        else{
            int prior=-1;
            for(int i=0;i<BEAT_IDS.size();i++){
                var cue=timing.cues().get(i);
                int frame=(int)Math.round(cue.startSeconds()*FPS);
                if(!BEAT_IDS.get(i).equals(cue.beatId())||frame<=prior||frame>=frames-15)blockers.add("CUE_ORDER_OR_BOUNDS");
                cues.put(cue.beatId(),frame);
                prior=frame;
            }
            if(cues.keySet().containsAll(BEAT_IDS)&&!validPacing(cues))
                blockers.add("SHOT08_REAL_EVENT_PACING_REQUIRED");
        }

        if(sourceCommit==null || !sourceCommit.matches("[a-f0-9]{40}")) {
            blockers.add("SHARED_WORKER_SOURCE_SHA_REQUIRED");
        }else{
            boolean workerReady=jdbc.sql("""
                    select exists(select 1 from episode_factory_worker_capability
                      where source_commit=:sha and build_checked=true
                        and last_heartbeat_at>now()-interval '120 seconds'
                        and bundled_scenes @> '["EP005-SHOT08"]'::jsonb)
                    """).param("sha",sourceCommit).query(Boolean.class).single();
            if(!workerReady)blockers.add("MATCHING_EP005_SCENE_NOT_PROVED_BY_SHARED_WORKER");
        }
        return new Readiness(blockers.isEmpty(),"EP005","SHOT08",
                value.takeId().toString(),EpisodePackageValidator.sha256(value.narration()),
                SOURCE_SHA,frames,Map.copyOf(cues),sourceCommit,List.copyOf(blockers),
                blockers.isEmpty()?
                        "An explicit audited Director CPU approval can queue one SHOT08 REVIEW render.":
                        "Resolve blockers before requesting CPU. No automatic paid render.");
    }


    static boolean validPacing(Map<String,Integer> c){
        if(!c.keySet().containsAll(BEAT_IDS))return false;
        return c.get("SHOT08_E04")-c.get("SHOT08_E02")>=MRAP_MIN
                &&c.get("SHOT08_E09")-c.get("SHOT08_E07")>=REPLICATION_MIN
                &&c.get("SHOT08_E03")-c.get("SHOT08_E02")>=24
                &&c.get("SHOT08_E05")-c.get("SHOT08_E04")>=24
                &&c.get("SHOT08_E10")-c.get("SHOT08_E09")>=36
                &&c.get("SHOT08_E11")-c.get("SHOT08_E10")>=36
                &&c.get("SHOT08_E12")-c.get("SHOT08_E11")>=24;
    }

    // Read-only, bounded runtime diagnostic. No manufactured Director identity,
    // no new public route, no render, no voice creation or media mutation.
    @org.springframework.scheduling.annotation.Scheduled(initialDelay=15000,fixedDelay=20000)
    public void verifyDeployedShot08Inputs() {
        String sha=System.getenv("RAILWAY_GIT_COMMIT_SHA");
        if(sha==null||!sha.matches("[a-f0-9]{40}")||!sha.equals(approvedCommit)
                ||auditDone.get()||auditAttempts.incrementAndGet()>12)return;
        try {
            record Owner(String issuer,String subject) {}
            Owner owner=jdbc.sql("""
                select director_issuer,director_subject from episode_package_import
                where id=:id and episode_key='EP005' and source_sha256=:source
                """).param("id",AUDIT_PACKAGE).param("source",SOURCE_SHA)
                .query((rs,n)->new Owner(rs.getString("director_issuer"),rs.getString("director_subject")))
                .optional().orElseThrow();
            Readiness checked=readinessOwned(AUDIT_PACKAGE,owner.issuer(),owner.subject());
            if(!checked.ready()){
                LOG.warn("EP005_SHOT08_DEPLOYMENT_READINESS_BLOCKED source={} blockers={} frames={} events={}",sha,checked.blockers(),checked.durationInFrames(),checked.cueFrames());
                return;
            }
            LOG.info("EP005_SHOT08_DEPLOYMENT_READINESS_PASS source={} frames={} cues={} blockers=[]",sha,checked.durationInFrames(),checked.cueFrames().size());
            LOG.info("EP005_SHOT08_REAL_EVENT_CLOCK_PASS events={}",checked.cueFrames());
            auditDone.set(true);
        } catch(Exception failure) {
            LOG.warn("EP005_SHOT08_DEPLOYMENT_READINESS_ERROR type={}",failure.getClass().getSimpleName());
        }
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
                "An EP005 SHOT08 job already exists for this approved Take and source revision. Inspect it; no duplicate CPU spend.");

        Map<String,Object> props=new LinkedHashMap<>();
        props.put("durationInFrames",ready.durationInFrames());
        props.put("sourceSha256",SOURCE_SHA);
        props.put("worldStartFrame",0);
        props.put("previewOnly",false);
        props.put("voiceTakeId",ready.selectedTakeId());
        props.put("scriptRevision",selected(packageId).revision());
        props.put("narrationSha256",ready.narrationSha256());
        props.put("cueFrames",ready.cueFrames());
        props.put("assetSha256",assetSha);
        props.put("episodeKey","EP005");
        props.put("shotKey","SHOT08");
        props.put("expectedSourceCommit",request.expectedSourceCommit());
        props.put("packageId",packageId.toString());
        props.put("directorCpuApproved",true);
        props.put("renderRequestId",request.requestId().toString());
        Previous predecessor=previous(packageId);
        if(predecessor==null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Locked SHOT07 V2 predecessor missing.");
        try{
            JsonNode prior=mapper.readTree(predecessor.props());
            Map<String,Object> previousProps=new LinkedHashMap<>();
            for(String field:List.of("durationInFrames","cueFrames","termStartFrame","manifestStartFrame","percentFrame","dropFrame","verifiedStartFrame","previewOnly","directorCpuApproved","voiceTakeId","expectedSourceCommit","sourceSha256","assetSha256","previousProps","previousRenderId","previousSourceCommit","previousVideoSha256")){
                if(!prior.hasNonNull(field))throw new IllegalArgumentException("Missing predecessor prop "+field);
                previousProps.put(field,prior.get(field));
            }
            props.put("previousProps",previousProps);
        }catch(Exception invalid){throw new ResponseStatusException(HttpStatus.CONFLICT,"Locked SHOT07 input props are invalid.");}
        props.put("previousRenderId",PREVIOUS_RENDER);
        props.put("previousSourceCommit",PREVIOUS_SOURCE);
        props.put("previousVideoSha256",predecessor.sha());
        props.put("previousFrameCount",PREVIOUS_FRAMES);
        props.put("previousLastEncodedFrame",PREVIOUS_FRAMES-1);
        return renders.ensureVerifiedEp005Shot08Preview(props);
    }

}
