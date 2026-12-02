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
public class Ep005Shot09DirectorRenderService {
    public static final String COMPOSITION="EP005-SHOT09-FAILOVER-CORRECT-DESTINATION-V1-VISUAL";
    public static final String SOURCE_SHA="778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f";
    public static final int FPS=30;
    public static final int BREATH_FRAMES=0;
    public static final String PREVIOUS_SOURCE="9948c3e1d228a1c9dc0cde62d81b477d9732fe55";
    public static final String PREVIOUS_COMPOSITION="EP005-SHOT08-MULTI-REGION-RELEASE-V1-VISUAL";
    public static final String NARRATION_WHITESPACE_SHA="268c2b9729c483df9f08c83222695f984880221cfb80939a613b331efd57b91d";
    private static final int FAILOVER_MIN=192;
    static final List<String> EDITORIAL_ANCHORS=List.of(
            "Now imagine a failure during a later patch rollout",
            "Region A becomes unavailable",
            "Players requesting valid, authorized content already in the cache may not notice",
            "But a player asking for a missing piece of version one point one still needs the origin",
            "Region B is online, but it only has the older version",
            "the required object is missing",
            "we can direct new requests toward Region C",
            "which has the correct files and enough spare capacity",
            "failover",
            "But automatic routing alone does not know which files exist",
            "A healthy server is not necessarily a correct destination",
            "We need both");
    static final List<String> BEAT_IDS=java.util.stream.IntStream.rangeClosed(1,12)
            .mapToObj(i->String.format(java.util.Locale.ROOT,"SHOT09_E%02d",i)).toList();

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
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(Ep005Shot09DirectorRenderService.class);
    private final java.util.concurrent.atomic.AtomicBoolean auditDone=new java.util.concurrent.atomic.AtomicBoolean();
    private final java.util.concurrent.atomic.AtomicInteger auditAttempts=new java.util.concurrent.atomic.AtomicInteger();

    public Ep005Shot09DirectorRenderService(JdbcClient jdbc,ObjectMapper mapper,
            RemotionRenderController renders,MediaObjectStore storage,EpisodePackageCueTimingVerifier verifier,
            @org.springframework.beans.factory.annotation.Value("${MEDIA_OS_EP005_SHOT09_APPROVED_WORKER_COMMIT:}") String approvedCommit,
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
                    and s.shot_key='SHOT09'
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

    // The Director approved SHOT08 in chat. EP005 has no independent film-lock receipt
    // exposed here. Accept only the unique successful exact-source candidate; never
    // select an arbitrary latest render or invent a frame count.
    record Previous(UUID id,String sha,String props,int frames,long bytes) {}
    private Previous previous(UUID packageId){
        var actor=DirectorIdentity.requireDirector();
        return previousOwned(packageId,actor.issuer(),actor.subject());
    }

    private Previous previousOwned(UUID packageId,String issuer,String subject){
        List<Previous> candidates=jdbc.sql("""
            select r.id,r.video_sha256,r.input_props::text as props,r.duration_in_frames,r.video_object_bytes
              from remotion_render r join episode_package_import p
                on p.id::text=r.input_props->>'packageId'
             where p.id=:packageId and p.episode_key='EP005'
               and p.director_issuer=:issuer and p.director_subject=:subject
               and p.source_sha256=:source
               and r.project_id='11111111-1111-1111-1111-111111111111'::uuid
               and r.composition_id=:composition and r.profile='REVIEW' and r.status='SUCCEEDED'
               and r.width=1920 and r.height=1080 and r.fps=30
               and r.duration_in_frames between 600 and 9000
               and r.input_props->>'durationInFrames'=r.duration_in_frames::text
               and r.input_props->>'expectedSourceCommit'=:commit
               and r.input_props->>'sourceSha256'=:source
               and r.input_props->>'episodeKey'='EP005' and r.input_props->>'shotKey'='SHOT08'
               and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
               and r.input_props->>'assetSha256'=:logo
               and r.input_props->>'previousRenderId'='c53ac399-d60b-4a1c-aa2e-429c06fd6688'
               and jsonb_typeof(r.input_props->'cueFrames')='object'
               and r.video_object_key is not null and r.video_object_bytes between 1024 and 33554432
               and r.video_sha256 ~ '^[a-f0-9]{64}$'
             limit 2
            """).param("packageId",packageId).param("issuer",issuer).param("subject",subject)
              .param("source",SOURCE_SHA).param("composition",PREVIOUS_COMPOSITION)
              .param("commit",PREVIOUS_SOURCE).param("logo",assetSha)
              .query((rs,n)->new Previous(rs.getObject("id",UUID.class),rs.getString("video_sha256"),
                     rs.getString("props"),rs.getInt("duration_in_frames"),rs.getLong("video_object_bytes")))
              .list();
        if(candidates.size()!=1)return null;
        Previous result=candidates.get(0);
        try {
            predecessorProps(result);
            return result;
        }catch(Exception invalid){return null;}
    }
    private Map<String,Object> predecessorProps(Previous predecessor) throws Exception {
        JsonNode prior=mapper.readTree(predecessor.props());
        Map<String,Object> previousProps=new LinkedHashMap<>();
        for(String field:List.of("durationInFrames","cueFrames","previewOnly","directorCpuApproved",
                "voiceTakeId","narrationSha256","expectedSourceCommit","sourceSha256","assetSha256",
                "previousProps","previousRenderId","previousSourceCommit","previousVideoSha256",
                "previousFrameCount","previousLastEncodedFrame")){
            if(!prior.hasNonNull(field))throw new IllegalArgumentException("Missing predecessor prop "+field);
            previousProps.put(field,prior.get(field));
        }
        if(prior.path("durationInFrames").asInt()!=predecessor.frames()||
           !PREVIOUS_SOURCE.equals(prior.path("expectedSourceCommit").asText())||
           prior.path("previewOnly").asBoolean(true)||!prior.path("directorCpuApproved").asBoolean(false)||
           prior.path("cueFrames").size()!=13||prior.path("voiceTakeId").asText("").isBlank())
            throw new IllegalArgumentException("Prior render contract changed");
        return previousProps;
    }
    private Map<String,Object> predecessorReceipt(UUID packageId,Previous prior){
        Map<String,Object> receipt=new LinkedHashMap<>();
        receipt.put("episodeKey","EP005");receipt.put("shotKey","SHOT08");
        receipt.put("packageId",packageId.toString());receipt.put("composition",PREVIOUS_COMPOSITION);
        receipt.put("sourceCommit",PREVIOUS_SOURCE);receipt.put("width",1920);receipt.put("height",1080);
        receipt.put("fps",30);receipt.put("renderId",prior.id().toString());receipt.put("status","SUCCEEDED");
        receipt.put("profile","REVIEW");receipt.put("directorCpuApproved",true);receipt.put("previewOnly",false);
        receipt.put("frameCount",prior.frames());receipt.put("videoBytes",prior.bytes());
        receipt.put("videoSha256",prior.sha());
        return receipt;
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
            return new Readiness(false,"EP005","SHOT09",null,null,SOURCE_SHA,0,
                    Map.of(),sourceCommit,List.of("DIRECTOR_APPROVED_CURRENT_TAKE_MISSING"),
                    "Approve a current-revision SHOT09 Take in Voice Studio first.");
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
        if(previousOwned(packageId,issuer,subject)==null)blockers.add("DIRECTOR_APPROVED_SHOT08_EXACT_SOURCE_RENDER_MISSING_OR_AMBIGUOUS");
        if(!storage.writable())blockers.add("P0_PRIVATE_VIDEO_STORAGE_NOT_WRITABLE");

        int frames=value.duration()==null?0:
                BREATH_FRAMES+(int)Math.ceil(value.duration().doubleValue()*FPS)+45;
        if(frames<600 || frames>9000)
            blockers.add("MEASURED_DURATION_EXCEEDS_EP005_SHOT09_BOUND");
        Map<String,Integer> cues=new LinkedHashMap<>();
        var original=verifier.verify(value.narration(),value.storyJson(),value.alignmentJson(),value.duration());
        if(!original.verified())blockers.add("ORIGINAL_IMPORTED_CUES_NOT_VERIFIED: "+original.failureCode());
        var timing=verifier.verify(value.narration(),editorialStory(),value.alignmentJson(),value.duration());
        if(!timing.verified()||timing.cues().size()!=BEAT_IDS.size())blockers.add("SHOT09_REAL_EDITORIAL_CUES_NOT_VERIFIED: "+timing.failureCode());
        else{
            int prior=-1;
            for(int i=0;i<BEAT_IDS.size();i++){
                var cue=timing.cues().get(i);
                int frame=(int)Math.round(cue.startSeconds()*FPS);
                if(!BEAT_IDS.get(i).equals(cue.beatId())||frame<=prior||frame>=frames-15)blockers.add("CUE_ORDER_OR_BOUNDS");
                cues.put(cue.beatId(),frame);
                prior=frame;
            }
            if(cues.keySet().containsAll(BEAT_IDS)&&!validPacing(cues,frames))
                blockers.add("SHOT09_REAL_EVENT_PACING_REQUIRED");
        }

        if(sourceCommit==null || !sourceCommit.matches("[a-f0-9]{40}")) {
            blockers.add("SHARED_WORKER_SOURCE_SHA_REQUIRED");
        }else{
            boolean workerReady=jdbc.sql("""
                    select exists(select 1 from episode_factory_worker_capability
                      where source_commit=:sha and build_checked=true
                        and last_heartbeat_at>now()-interval '120 seconds'
                        and bundled_scenes @> '["EP005-SHOT09"]'::jsonb)
                    """).param("sha",sourceCommit).query(Boolean.class).single();
            if(!workerReady)blockers.add("MATCHING_EP005_SCENE_NOT_PROVED_BY_SHARED_WORKER");
        }
        return new Readiness(blockers.isEmpty(),"EP005","SHOT09",
                value.takeId().toString(),EpisodePackageValidator.sha256(value.narration()),
                SOURCE_SHA,frames,Map.copyOf(cues),sourceCommit,List.copyOf(blockers),
                blockers.isEmpty()?
                        "An explicit audited Director CPU approval can queue one SHOT09 REVIEW render.":
                        "Resolve blockers before requesting CPU. No automatic paid render.");
    }


    static boolean validPacing(Map<String,Integer> c,int frames){
        if(!c.keySet().containsAll(BEAT_IDS))return false;
        return c.get("SHOT09_E03")-c.get("SHOT09_E02")>=24
                &&c.get("SHOT09_E04")-c.get("SHOT09_E03")>=48
                &&c.get("SHOT09_E05")-c.get("SHOT09_E04")>=48
                &&c.get("SHOT09_E06")-c.get("SHOT09_E05")>=48
                &&c.get("SHOT09_E07")-c.get("SHOT09_E06")>=24
                &&c.get("SHOT09_E08")-c.get("SHOT09_E07")>=12
                &&c.get("SHOT09_E09")-c.get("SHOT09_E08")>=24
                &&frames-c.get("SHOT09_E09")>=FAILOVER_MIN;
    }

    // Read-only, bounded runtime diagnostic. No manufactured Director identity,
    // no new public route, no render, no voice creation or media mutation.
    @org.springframework.scheduling.annotation.Scheduled(initialDelay=15000,fixedDelay=20000)
    public void verifyDeployedShot09Inputs() {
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
                LOG.warn("EP005_SHOT09_DEPLOYMENT_READINESS_BLOCKED source={} blockers={} frames={} events={}",sha,checked.blockers(),checked.durationInFrames(),checked.cueFrames());
                return;
            }
            LOG.info("EP005_SHOT09_DEPLOYMENT_READINESS_PASS source={} frames={} cues={} blockers=[]",sha,checked.durationInFrames(),checked.cueFrames().size());
            LOG.info("EP005_SHOT09_REAL_EVENT_CLOCK_PASS events={}",checked.cueFrames());
            auditDone.set(true);
        } catch(Exception failure) {
            LOG.warn("EP005_SHOT09_DEPLOYMENT_READINESS_ERROR type={}",failure.getClass().getSimpleName());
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
                "An EP005 SHOT09 job already exists for this approved Take and source revision. Inspect it; no duplicate CPU spend.");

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
        props.put("shotKey","SHOT09");
        props.put("expectedSourceCommit",request.expectedSourceCommit());
        props.put("packageId",packageId.toString());
        props.put("directorCpuApproved",true);
        props.put("renderRequestId",request.requestId().toString());
        Previous predecessor=previous(packageId);
        if(predecessor==null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Exact Director-approved SHOT08 source render missing or ambiguous.");
        try{
            props.put("previousProps",predecessorProps(predecessor));
        }catch(Exception invalid){throw new ResponseStatusException(HttpStatus.CONFLICT,"Locked SHOT08 input props are invalid.");}
        props.put("previousRenderId",predecessor.id().toString());
        props.put("previousSourceCommit",PREVIOUS_SOURCE);
        props.put("previousVideoSha256",predecessor.sha());
        props.put("previousFrameCount",predecessor.frames());
        props.put("previousLastEncodedFrame",predecessor.frames()-1);
        props.put("previousReceipt",predecessorReceipt(packageId,predecessor));
        return renders.ensureVerifiedEp005Shot09Preview(props);
    }

}
