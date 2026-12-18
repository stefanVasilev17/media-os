package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
public class EpisodeCodeWorkerPreflightService {
    private static final int FPS=30;
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final EpisodeMultiShotExecutionService jobs;
    private final EpisodePackageVoiceReadinessService readiness;
    private final RemotionReusableAssetRegistry assets;
    private final RemotionMotionCandidateCatalog motions;

    public EpisodeCodeWorkerPreflightService(JdbcClient jdbc,ObjectMapper mapper,
            EpisodeMultiShotExecutionService jobs,
            EpisodePackageVoiceReadinessService readiness,
            RemotionReusableAssetRegistry assets) {
        this.jdbc=jdbc;
        this.mapper=mapper;
        this.jobs=jobs;
        this.readiness=readiness;
        this.assets=assets;
        RemotionMotionCandidateCatalog loaded=null;
        try {
            loaded=RemotionMotionCandidateCatalog.load(mapper,assets);
        } catch(Exception error) {
            org.slf4j.LoggerFactory.getLogger(EpisodeCodeWorkerPreflightService.class)
                    .error("Motion library unavailable; future code-worker planning blocked",error);
        }
        this.motions=loaded;
    }

    public record AssetMatch(String requestedKey,String resolution,
                             String component,String assetStatus,
                             String sourcePath,String verifiedGitBlobSha,
                             @JsonInclude(JsonInclude.Include.NON_EMPTY)
                             List<RemotionReusableAssetRegistry.LibraryMatch> candidateMatches) {
        public AssetMatch(String requestedKey,String resolution,String component,String assetStatus,
                          String sourcePath,String verifiedGitBlobSha) {
            this(requestedKey,resolution,component,assetStatus,sourcePath,verifiedGitBlobSha,List.of());
        }
    }
    public record Cue(String beatId,String anchor,double startSeconds,double endSeconds,
                      int startFrame,int endFrame) {}
    public record ShotPlan(String shotKey,int shotIndex,String proposedFilePath,
                           int narrationRevision,String selectedTakeId,
                           BigDecimal measuredAudioSeconds,int durationInFrames,
                           String visualGoal,String cameraDirection,
                           List<AssetMatch> assets,List<Cue> verifiedCues,
                           int unresolvedAssets,boolean codeProposalAllowed,
                           @JsonInclude(JsonInclude.Include.NON_NULL)
                           RemotionDeterministicScenePlanner.Plan deterministicScenePlan) {
        public ShotPlan(String shotKey,int shotIndex,String proposedFilePath,int narrationRevision,
                        String selectedTakeId,BigDecimal measuredAudioSeconds,int durationInFrames,
                        String visualGoal,String cameraDirection,List<AssetMatch> assets,List<Cue> verifiedCues,
                        int unresolvedAssets,boolean codeProposalAllowed) {
            this(shotKey,shotIndex,proposedFilePath,narrationRevision,selectedTakeId,measuredAudioSeconds,
                    durationInFrames,visualGoal,cameraDirection,assets,verifiedCues,unresolvedAssets,codeProposalAllowed,null);
        }
    }
    public record Preflight(UUID packageId,UUID jobId,String episodeKey,
                            String state,String sourceSha256,String readinessFingerprint,
                            String currentReadinessFingerprint,boolean sameVoiceSnapshot,
                            String assetCatalogVersion,String assetCatalogSha256,
                            String assetReferenceGitSha,String productionInputCandidateSha256,
                            String dependencyStatus,String repository,String allowedOutputPrefix,
                            int registeredAssets,int totalShots,int missingAssetKeys,
                            boolean providerDispatchEnabled,boolean canStartAgent,
                            String nextAction,List<ShotPlan> shots,
                            @JsonInclude(JsonInclude.Include.NON_NULL)
                            RemotionMotionCandidateCatalog.View motionLibrary) {}
    record Source(String key,int shotIndex,int revision,String take,
                  BigDecimal measuredSeconds,String visual,String verifiedCues,boolean sourceMatchesCurrent) {
        Source(String key,int shotIndex,int revision,String take,BigDecimal measuredSeconds,String visual,String verifiedCues) {
            this(key,shotIndex,revision,take,measuredSeconds,visual,verifiedCues,true);
        }
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Preflight plan(UUID packageId,UUID jobId) {
        var job=jobs.get(packageId,jobId);
        String prefix=safePrefix(job.episodeKey(),job.repository(),job.codePathPrefix());
        var current=readiness.report(packageId);
        boolean same=job.readinessFingerprint().equals(current.readinessFingerprint())
                && job.sourceSha256().equals(current.sourceSha256())
                && current.eligibleForAiBudgetReview();

        List<Source> sources=jdbc.sql("""
                select t.shot_key,t.shot_index,t.narration_revision,t.approved_take_id,
                       t.measured_audio_seconds,t.original_visual_story::text,t.verified_cues::text,
                       coalesce(t.original_visual_story=s.original_visual_story,false) as source_matches_current
                  from episode_multi_shot_execution_task t
                  left join episode_package_shot s on s.package_id=:package and s.shot_key=t.shot_key
                 where t.job_id=:job order by t.shot_index
                """).param("job",jobId).param("package",packageId).query((rs,n)->new Source(
                rs.getString("shot_key"),rs.getInt("shot_index"),
                rs.getInt("narration_revision"),
                rs.getObject("approved_take_id",UUID.class).toString(),
                rs.getBigDecimal("measured_audio_seconds"),
                rs.getString("original_visual_story"),rs.getString("verified_cues"),rs.getBoolean("source_matches_current")))
                .list();

        if(sources.isEmpty() || sources.size()!=job.totalTasks()
                || sources.size()!=job.tasks().size())
            throw conflict("Prepared Multi-SHOT job lacks a complete source snapshot.");

        List<ShotPlan> shotPlans=new ArrayList<>();
        int missing=0;
        int premiumCandidates=0;
        int cinematicCandidates=0;
        boolean premiumEpisode=RemotionPremiumCandidateCatalog.eligible(job.episodeKey());
        if(premiumEpisode&&motions==null)throw conflict("Library First motion catalog unavailable; candidate planning blocked.");
        var scenePlanner=premiumEpisode?new RemotionDeterministicScenePlanner(mapper,assets,motions):null;
        for(int i=0;i<sources.size();i++){
            Source source=sources.get(i);
            String expected=String.format(Locale.ROOT,"SHOT%02d",i+1);
            if(source.shotIndex()!=i+1 || !expected.equals(source.key())
                    || source.measuredSeconds()==null
                    || source.measuredSeconds().signum()<=0)
                throw conflict("Prepared SHOT order/audio evidence is invalid.");

            JsonNode story=parse(source.visual(),"original visual story");
            JsonNode cues=parse(source.verifiedCues(),"verified voice cues");
            if(!story.isObject() || !cues.isArray() || cues.isEmpty()
                    || !story.path("visualBeats").isArray()
                    || story.path("visualBeats").size()!=cues.size())
                throw conflict("Original visual story and measured voice cues differ.");

            int frameCount=framesForDuration(source.measuredSeconds());
            Set<String> requested=new LinkedHashSet<>();
            addAssetKeys(story.path("assetKeys"),requested);
            for(JsonNode beat:story.path("visualBeats"))addAssetKeys(beat.path("assets"),requested);
            List<AssetMatch> resolved=new ArrayList<>();
            for(String key:requested){
                AssetMatch match=resolveAsset(assets,job.episodeKey(),key);
                resolved.add(match);
                if("NEW_ASSET_PROPOSAL_REQUIRED".equals(match.resolution()))missing++;
                if(RemotionPremiumCandidateCatalog.VISUAL.equals(match.sourcePath()))premiumCandidates++;
                if(isCinematic(match))cinematicCandidates++;
            }

            List<Cue> timed=new ArrayList<>();
            for(int beatIndex=0;beatIndex<cues.size();beatIndex++){
                JsonNode cue=cues.get(beatIndex);
                JsonNode original=story.path("visualBeats").get(beatIndex);
                if(!Objects.equals(cue.path("beatId").asText(),original.path("beatId").asText())
                        || !cue.path("startSeconds").isNumber()
                        || !cue.path("endSeconds").isNumber())
                    throw conflict("Verified voice cue does not match the original ordered visual beat.");
                double begin=cue.path("startSeconds").asDouble();
                double end=cue.path("endSeconds").asDouble();
                int startFrame=frameFromSeconds(begin,false,frameCount);
                int endFrame=frameFromSeconds(end,true,frameCount);
                if(end<begin || endFrame<=startFrame)
                    throw conflict("Verified cue has no usable frame duration.");
                timed.add(new Cue(cue.path("beatId").asText(),
                        cue.path("cueAnchor").asText(""),
                        begin,end,startFrame,endFrame));
            }

            RemotionDeterministicScenePlanner.Plan scenePlan=null;
            if(scenePlanner!=null&&RemotionDeterministicScenePlanner.requested(story,resolved)) {
                var snapshot=job.tasks().get(i);
                boolean sameShot=source.key().equals(snapshot.shotKey())
                        &&source.revision()==snapshot.narrationRevision()
                        &&source.take().equals(snapshot.approvedTakeId())
                        &&source.measuredSeconds().compareTo(snapshot.measuredAudioSeconds())==0;
                boolean currentCues=source.sourceMatchesCurrent()&&sameCurrentCues(current,source,timed,i);
                scenePlan=scenePlanner.plan(packageId,job,source,story,resolved,timed,frameCount,same&&sameShot&&currentCues);
            }
            shotPlans.add(new ShotPlan(source.key(),source.shotIndex(),
                    proposalFilePath(prefix,source.shotIndex()),
                    source.revision(),source.take(),source.measuredSeconds(),
                    frameCount,story.path("visualGoal").asText(""),
                    story.path("cameraDirection").asText(""),
                    List.copyOf(resolved),List.copyOf(timed),
                    (int)resolved.stream().filter(x->x.component()==null).count(),
                    false,scenePlan));
        }

        String catalogFingerprint=premiumEpisode?assets.libraryFingerprint():assets.fingerprint();
        String referenceCommit=premiumEpisode?RemotionCinematicCandidateCatalog.SOURCE_COMMIT:assets.catalog().sourceGitCommit();
        String catalogVersion=premiumEpisode?assets.catalog().schemaVersion()+"+"+RemotionPremiumCandidateCatalog.SCHEMA
                +"+"+RemotionCinematicCandidateCatalog.SCHEMA:assets.catalog().schemaVersion();
        String snapshotHash=EpisodePackageValidator.sha256(
                job.sourceSha256()+"|"+job.readinessFingerprint()+"|"+
                catalogFingerprint+"|"+referenceCommit);
        String dependencyStatus=!same?"STALE_VOICE_READINESS"
                :missing>0?"MISSING_ASSET_DECISIONS_AND_GIT_REVALIDATION"
                :cinematicCandidates>0?"CINEMATIC_CANDIDATE_BUILD_RENDER_REVIEW_AND_SOURCE_PIN_REQUIRED"
                :premiumCandidates>0?"PREMIUM_CANDIDATE_BUILD_RENDER_REVIEW_AND_SOURCE_PIN_REQUIRED"
                :"PINNED_GIT_DEPENDENCIES_AND_DIRECTOR_START_REQUIRED";
        return new Preflight(packageId,jobId,job.episodeKey(),job.state(),
                job.sourceSha256(),job.readinessFingerprint(),
                current.readinessFingerprint(),same,
                catalogVersion,catalogFingerprint,
                referenceCommit,snapshotHash,
                dependencyStatus,job.repository(),prefix,
                premiumEpisode?assets.librarySize():assets.catalog().assets().size(),sources.size(),missing,
                false,false,
                cinematicCandidates>0?"LIBRARY FIRST: reuse candidate versions are discoverable, not authorized for production. Review the exact version and source evidence; provider dispatch remains disabled.":
                premiumCandidates>0?"Premium assets are discoverable candidates only. Revalidate exact candidate Git dependencies, complete native build and visual Director review. Provider dispatch remains disabled.":
                "Review explicit asset matches and missing assets. Pin and revalidate actual Git blobs and shared dependencies; then implement a separately approved, budget-metered Agent Code Worker. This preview never calls OpenAI or changes GitHub.",
                List.copyOf(shotPlans),premiumEpisode?motions.view():null);
    }

    private static boolean sameCurrentCues(EpisodePackageVoiceReadinessService.EpisodeReadiness readiness,
                                           Source source,List<Cue> timed,int index) {
        if(readiness.shots()==null||readiness.shots().size()<=index)return false;
        var shot=readiness.shots().get(index);
        if(!"VOICE_READY".equals(shot.status())||!shot.approvedCurrentRevision()||shot.unresolvedPaidRequest()
                ||!source.key().equals(shot.shotKey())||source.revision()!=shot.revision()
                ||!source.take().equals(shot.selectedTakeId())||shot.measuredDurationSeconds()==null
                ||source.measuredSeconds().compareTo(shot.measuredDurationSeconds())!=0
                ||shot.verifiedCues()==null||shot.verifiedCues().size()!=timed.size())return false;
        for(int i=0;i<timed.size();i++) {
            var a=timed.get(i);var b=shot.verifiedCues().get(i);
            if(!Objects.equals(a.beatId(),b.beatId())||!Objects.equals(a.anchor(),b.cueAnchor())
                    ||Double.compare(a.startSeconds(),b.startSeconds())!=0
                    ||Double.compare(a.endSeconds(),b.endSeconds())!=0)return false;
        }
        return true;
    }

    static boolean isCinematic(AssetMatch match) {
        return RemotionCinematicCandidateCatalog.V3.equals(match.sourcePath())
                || RemotionCinematicCandidateCatalog.V4.equals(match.sourcePath());
    }

    static AssetMatch resolveAsset(RemotionReusableAssetRegistry registry,String episode,String key) {
        if(RemotionPremiumCandidateCatalog.eligible(episode)) {
            final RemotionReusableAssetRegistry.LibraryDecision decision;
            try {
                decision=registry.libraryFirst(key);
            } catch(IllegalArgumentException | IllegalStateException error) {
                throw conflict("Library First asset lookup blocked: invalid request or unavailable trusted catalog.");
            }
            var asset=decision.asset();
            if(asset==null)return new AssetMatch(key,decision.resolution(),null,null,null,null);
            return new AssetMatch(key,decision.resolution(),asset.component(),asset.status(),
                    asset.sourcePath(),asset.gitBlobSha(),decision.matches());
        }
        var found=registry.resolve(key);
        if(found==null)return new AssetMatch(key,"NEW_ASSET_PROPOSAL_REQUIRED",null,null,null,null);
        return new AssetMatch(key,"DIRECTOR_LOCKED_REUSE_ONLY".equals(found.status())
                ?"REUSE_EXISTING_WITHOUT_MODIFICATION":"REVIEW_EXISTING_BEFORE_REUSE",
                found.component(),found.status(),found.sourcePath(),found.gitBlobSha());
    }

    static String safePrefix(String episode,String repository,String existingPrefix) {
        if(episode==null || !episode.matches("EP[0-9]{3,}")
                || episode.equals("EP001") || episode.equals("EP002")
                || !EpisodeAiProductionAuthorizationService.REPOSITORY.equals(repository))
            throw conflict("Only the Director-owned new-episode repository scope is allowed.");
        String expected="remotion-engine/src/episodes/"+
                episode.toLowerCase(Locale.ROOT)+"/";
        if(!expected.equals(existingPrefix))throw conflict("Unsafe code proposal prefix.");
        return expected;
    }

    static String proposalFilePath(String prefix,int index){
        if(prefix==null
                || !prefix.matches("remotion-engine/src/episodes/ep(?!001/|002/)[0-9]{3,}/")
                || index<1 || index>40)
            throw conflict("Generated file path is outside the approved episode.");
        return prefix+String.format(Locale.ROOT,"Shot%02dGeneratedScene.tsx",index);
    }

    static int framesForDuration(BigDecimal seconds) {
        if(seconds==null || seconds.signum()<=0
                || seconds.compareTo(new BigDecimal("3600"))>0)
            throw conflict("Actual audio duration is required for frame timing.");
        return seconds.multiply(BigDecimal.valueOf(FPS))
                .setScale(0,RoundingMode.CEILING).intValueExact();
    }

    static int frameFromSeconds(double seconds,boolean end,int durationFrames){
        if(!Double.isFinite(seconds) || seconds<0
                || seconds>durationFrames/(double)FPS+0.001)
            throw conflict("Voice cue exceeds measured audio frame bounds.");
        int calculated=end?(int)Math.ceil(seconds*FPS):(int)Math.floor(seconds*FPS);
        if(calculated>durationFrames)
            throw conflict("Voice cue cannot be silently clipped to the shot duration.");
        return calculated;
    }

    private void addAssetKeys(JsonNode array,Set<String> keys){
        if(array==null || array.isMissingNode() || array.isNull())return;
        if(!array.isArray() || array.size()>100)throw conflict("Invalid source visual asset keys.");
        for(JsonNode value:array) {
            if(!value.isTextual() || value.asText().isBlank()
                    || value.asText().length()>80)
                throw conflict("Invalid visual asset declaration in original source.");
            keys.add(value.asText());
        }
    }

    private JsonNode parse(String text,String source){
        try{return mapper.readTree(text);}
        catch(Exception ex){throw conflict("Malformed "+source+" in immutable job.");}
    }

    private static ResponseStatusException conflict(String reason){
        return new ResponseStatusException(HttpStatus.CONFLICT,reason);
    }
}
