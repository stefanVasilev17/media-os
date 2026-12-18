package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;

/** Owner-scoped, read-only SHOT01 planning. No writes, dispatch, media reads or render authorization. */
@Service
public class EpisodePackageScenePlanningService {
    private final JdbcClient jdbc;
    private final EpisodePackageImportService packages;
    private final EpisodePackageValidator validator;
    private final EpisodePackageVoiceReadinessService readiness;
    private final RemotionReusableAssetRegistry assets;
    private final RemotionGitDependencyPinService pins;
    private final String referenceCommit;

    public EpisodePackageScenePlanningService(JdbcClient jdbc, EpisodePackageImportService packages,
            EpisodePackageValidator validator, EpisodePackageVoiceReadinessService readiness,
            RemotionReusableAssetRegistry assets, RemotionGitDependencyPinService pins,
            @Value("${mediaos.scene-plan.reference-commit:}") String referenceCommit) {
        this.jdbc=jdbc; this.packages=packages; this.validator=validator; this.readiness=readiness;
        this.assets=assets; this.pins=pins; this.referenceCommit=referenceCommit;
    }

    public record Preview(UUID packageId, String episodeKey, String shotKey, String sourceSha256,
                          String readinessFingerprint, String referenceCommit, String catalogSha256,
                          String referenceDependencySha256, List<RemotionGitDependencyPinService.BlobEvidence> referenceFiles,
                          VoiceIdentity voice, ScenePlanPreview.Result result) {}
    public record VoiceIdentity(UUID takeId, int revision, BigDecimal measuredSeconds,
                                String narrationSha256, String audioSha256, long audioBytes,
                                String alignmentMetadataSha256, boolean storedReceiptMatched) {}
    record VoiceMetadata(String narration, String direction, UUID takeId, int revision,
                         BigDecimal duration, String audioSha, Long audioBytes, String alignment,
                         boolean matchingReceipt, boolean locked) {}

    private record Prepared(Preview preview, SceneSpec spec, VerifiedInputs input,
                            ScenePlanPreview.Reference reference, AssetResolver resolver) {
        Prepared(Preview preview) { this(preview,null,null,null,null); }
    }
    public record RevisionPreview(Preview baseline, SceneSpecRevision.Result revision) {}

    /** Internal server-owned planning context for receipt verification. No writes or authorization.
     * Existing first-shot continuity restrictions remain in prepare(). */
    record ProductionContext(Preview preview, ScenePlanVisualRevision.Context context, java.util.List<String> originalPrototypeHashes) {}
    ProductionContext productionContext(ScenePlanDirectorReviewPolicy.Scope scope, String shotKey) {
        return productionContext(scope,shotKey,null);
    }
    /** Only the receipt verifier supplies a predecessor; public preview remains first-SHOT only. */
    ProductionContext productionContext(ScenePlanDirectorReviewPolicy.Scope scope,String shotKey,Predecessor predecessor){
        var progress=ScenePlanDirectorReviewPolicy.progress(scope);
        if(!Objects.equals(progress.nextShot(),shotKey)||scope.activeWork()||scope.existingFilm()||scope.legacyApproval()
                ||(scope.locks().isEmpty()!=(predecessor==null)))throw new IllegalStateException("PRODUCTION_SCOPE_BLOCKED");
        if(predecessor!=null){
            var lock=scope.locks().getLast();
            if(!lock.shotKey().equals(predecessor.shotKey())||!lock.renderId().equals(predecessor.renderId())
                    ||!lock.videoSha256().equals(predecessor.videoSha256()))throw new IllegalStateException("PREDECESSOR_LOCK_CONTEXT_DRIFT");
        }
        var prepared=prepare(scope.packageId(),shotKey,false,predecessor);
        var preview=prepared.preview();
        if(!"PLAN_PREVIEW_ONLY".equals(preview.result().status())||prepared.spec()==null||prepared.input()==null
                ||prepared.resolver()==null||preview.voice()==null||!scope.packageId().equals(preview.packageId())
                ||!scope.episodeKey().equals(preview.episodeKey())||!scope.sourceSha256().equals(preview.sourceSha256())
                ||!shotKey.equals(preview.shotKey()))throw new IllegalStateException("CURRENT_SERVER_PLANNING_CONTEXT_REQUIRED");
        java.util.Set<String> used=new java.util.HashSet<>();
        prepared.spec().nodes().forEach(n->used.add(n.assetKey()));
        prepared.spec().flows().forEach(n->used.add(n.assetKey()));
        var shot=packages.get(scope.packageId()).shots().stream().filter(s->shotKey.equals(s.shotKey())).findFirst().orElseThrow();
        var originalHashes=ScenePlanProductionProofVerifier.hashes(shot.visualStory().path("sceneSpec").path("prototypeSelection").path("candidateSha256s"));
        return new ProductionContext(preview,new ScenePlanVisualRevision.Context(scope.packageId(),scope.sourceSha256(),
                ScenePlanDirectorReviewPolicy.chainSha256(scope),prepared.spec(),prepared.input(),java.util.Set.copyOf(used),prepared.resolver(),null,predecessor),originalHashes);
    }


    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    public Preview preview(UUID packageId, String shotKey) {
        return prepare(packageId,shotKey,false).preview();
    }

    /** Internal Director-only draft preview. No mutation route, revision history write or render request. */
    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    public RevisionPreview previewRevision(UUID packageId, String shotKey, SceneSpecRevision.Request request) {
        var prepared=prepare(packageId,shotKey,true);
        var baseline=prepared.preview();
        if (!"PLAN_PREVIEW_ONLY".equals(baseline.result().status()))
            return new RevisionPreview(baseline,new SceneSpecRevision.Result("BLOCKED",null,
                    baseline.result().blockers(),false,false,false));
        // All reads share the same owner-checked repeatable-read snapshot. Never clear a lock or approval.
        var source=packages.get(packageId);
        boolean protectedDownstream=jdbc.sql("""
                select exists(select 1 from episode_director_shot_lock where package_id=:package)
                    or exists(select 1 from episode_director_film where package_id=:package)
                    or exists(select 1 from episode_factory_production_run run join episode_factory_shot s
                      on s.run_id=run.id where run.package_id=:package and s.director_approved=true)
                """).param("package",packageId).query(Boolean.class).single();
        boolean active=jdbc.sql("""
                select exists(select 1 from remotion_render where status in ('QUEUED','RUNNING'))
                """).query(Boolean.class).single();
        var revision=SceneSpecRevision.propose(packageId,source.sourceSha256(),source.shotCount(),
                prepared.spec(),prepared.input(),prepared.reference(),baseline.result(),protectedDownstream,
                active,request,prepared.resolver());
        return new RevisionPreview(baseline,revision);
    }

    private Prepared prepare(UUID packageId, String shotKey, boolean revisionRequested) {
        return prepare(packageId,shotKey,revisionRequested,null);
    }
    private Prepared prepare(UUID packageId,String shotKey,boolean revisionRequested,Predecessor predecessor){
        var actor=DirectorIdentity.requireDirector();
        var source=packages.get(packageId); // existing authenticated owner lookup
        var shot=source.shots().stream().filter(s->s.shotKey().equals(shotKey)).findFirst()
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"SHOT not found for this Director."));
        if (revisionRequested && !SceneProductionPreflight.eligible(source.episodeKey()))
            return blocked(source,shotKey,"PROTECTED_OR_SYNTHETIC_EPISODE");
        if (!SceneSpecIntake.eligibleEpisode(source.episodeKey())) return blocked(source,shotKey,"PROTECTED_EPISODE");
        if (predecessor==null && !"SHOT01".equals(shotKey)) return blocked(source,shotKey,"PREDECESSOR_CONTINUITY_NOT_IMPLEMENTED");
        if(predecessor!=null && (revisionRequested||!SceneProductionPreflight.eligible(source.episodeKey())
                ||!shotKey.matches("SHOT(0[2-9]|[1-3][0-9]|40)")
                ||!String.format(java.util.Locale.ROOT,"SHOT%02d",Integer.parseInt(shotKey.substring(4))-1).equals(predecessor.shotKey())))
            return blocked(source,shotKey,"INVALID_CONTINUED_PREVIEW_SCOPE");
        if (!shot.visualStory().has("sceneSpec")) return blocked(source,shotKey,"NO_TYPED_SCENE_SPEC");
        // Re-hash original bytes (not a reserialization of JSONB) and compare the stored SHOT.
        String raw=jdbc.sql("""
                select original_source_text from episode_package_import
                 where id=:package and director_issuer=:issuer and director_subject=:subject
                """).param("package",packageId).param("issuer",actor.issuer()).param("subject",actor.subject())
                .query(String.class).optional().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Package not found."));
        var checked=validator.validate(source.sourceFileName(),raw,source.sourceSha256());
        if (!checked.episodeKey().equals(source.episodeKey()) || checked.shotCount()!=source.shotCount()
                || shot.shotIndex()!=Integer.parseInt(shotKey.substring(4)) || shot.shotIndex()>source.shotCount()
                || !checked.document().path("shots").path(shot.shotIndex()-1).equals(shot.visualStory())
                || !Objects.equals(shot.narration(),shot.visualStory().path("narration").textValue())
                || !Objects.equals(shot.voiceDirection(),shot.visualStory().path("voiceDirection").textValue()))
            return blocked(source,shotKey,"STORED_SHOT_SOURCE_MISMATCH");
        SceneSpec spec=EpisodePackageSceneSpecReader.read(source.episodeKey(),shot.visualStory());
        if (spec.selectedPrototypeSha256()==null) return blocked(source,shotKey,"PROTOTYPE_SELECTION_NOT_RECORDED");
        var ready=readiness.report(packageId); // joins this repeatable-read transaction
        if (!source.sourceSha256().equals(ready.sourceSha256()) || !source.episodeKey().equals(ready.episodeKey()))
            return blocked(source,shotKey,"PACKAGE_READINESS_SOURCE_MISMATCH");
        var current=ready.shots().stream().filter(s->s.shotKey().equals(shotKey)).findFirst().orElse(null);
        if (current==null || !current.approvedCurrentRevision() || current.unresolvedPaidRequest()
                || !"VOICE_READY".equals(current.status()) || !"HEAR_SEE_CUES_VERIFIED".equals(current.timingStatus())
                || !current.blockers().isEmpty() || current.selectedTakeId()==null || current.verifiedCues().isEmpty())
            return blocked(source,shotKey,"CURRENT_VOICE_OR_CUE_NOT_READY");
        UUID take=UUID.fromString(current.selectedTakeId());
        var voice=jdbc.sql("""
                select r.narration,r.voice_direction,t.id,t.revision,t.duration_seconds,
                       t.audio_sha256,t.audio_size_bytes,t.generated_alignment::text as alignment_json,
                       (t.storage_status='OBJECT_VERIFIED' and t.audio is null
                         and t.audio_object_key like 'mediaos/media/voice/v1/%'
                         and t.provider_request_id is not null and length(trim(t.provider_request_id))>0
                         and exists(select 1 from episode_package_voice_request q
                           where q.shot_id=s.id and q.revision=r.revision and q.status='COMPLETED'
                             and q.narration_sha256=:narrationSha and q.completed_at is not null
                             and q.provider_request_id=t.provider_request_id
                             and q.uploaded_object_key=t.audio_object_key
                             and q.uploaded_object_sha256=t.audio_sha256
                             and q.uploaded_object_bytes=t.audio_size_bytes)) as receipt_matches,
                       (exists(select 1 from episode_director_shot_lock l where l.package_id=p.id and l.shot_key=s.shot_key)
                         or exists(select 1 from episode_director_film f where f.package_id=p.id)
                         or exists(select 1 from episode_factory_production_run run join episode_factory_shot fs
                            on fs.run_id=run.id where run.package_id=p.id and fs.shot_key=s.shot_key and fs.director_approved=true)) as locked
                  from episode_package_import p join episode_package_shot s on s.package_id=p.id
                  join episode_package_shot_revision r on r.shot_id=s.id and r.revision=:revision
                  join episode_package_voice_take t on t.shot_id=s.id and t.revision=r.revision and t.id=:take
                 where p.id=:package and p.director_issuer=:issuer and p.director_subject=:subject and s.shot_key=:shot
                """).param("package",packageId).param("issuer",actor.issuer()).param("subject",actor.subject())
                .param("shot",shotKey).param("revision",current.revision()).param("take",take)
                .param("narrationSha",EpisodePackageValidator.sha256(shot.narration()))
                .query((rs,n)->new VoiceMetadata(rs.getString("narration"),rs.getString("voice_direction"),
                        rs.getObject("id",UUID.class),rs.getInt("revision"),rs.getBigDecimal("duration_seconds"),
                        rs.getString("audio_sha256"),rs.getObject("audio_size_bytes",Long.class),rs.getString("alignment_json"),
                        rs.getBoolean("receipt_matches"),rs.getBoolean("locked"))).optional().orElse(null);
        if (voice==null) return blocked(source,shotKey,"CURRENT_VOICE_METADATA_MISSING");
        if (voice.locked()) return blocked(source,shotKey,"PROTECTED_SHOT_OR_FILM_LOCK");
        if (!voiceMatches(voice,shot,current,take)) return blocked(source,shotKey,"CURRENT_VOICE_RECEIPT_NOT_VERIFIED");
        // Only a server-configured immutable reference is allowed. No client-supplied commit and no fallback to main.
        if (referenceCommit==null || !referenceCommit.matches("[a-f0-9]{40}"))
            return blocked(source,shotKey,"REFERENCE_COMMIT_NOT_CONFIGURED");
        var pin=pins.verifyLegacyReference(referenceCommit);
        if (!"GIT_DEPENDENCIES_PINNED_AND_VERIFIED".equals(pin.status()) || !pin.blockers().isEmpty()
                || !referenceCommit.equals(pin.pinnedCommit()) || !assets.fingerprint().equals(pin.registryCatalogSha256()))
            return new Prepared(new Preview(packageId,source.episodeKey(),shotKey,source.sourceSha256(),ready.readinessFingerprint(),
                    pin.pinnedCommit(),pin.registryCatalogSha256(),null,pin.files(),null,
                    new ScenePlanPreview.Result("BLOCKED",null,null,
                            java.util.stream.Stream.concat(java.util.stream.Stream.of("EXACT_REFERENCE_SOURCE_NOT_VERIFIED"),
                                    pin.blockers().stream()).distinct().toList(),false,false)));
        var input=new VerifiedInputs(source.episodeKey(),shotKey,voice.revision(),take,
                EpisodePackageValidator.sha256(voice.narration()),voice.audioSha(),
                EpisodePackageValidator.sha256(voice.alignment()),pin.productionDependencySha256(),predecessor==null?null:predecessorStateSha256(predecessor),
                voice.duration(),current.verifiedCues().stream().map(c->new Cue(c.beatId(),
                        BigDecimal.valueOf(c.startSeconds()),BigDecimal.valueOf(c.endSeconds()))).toList());
        var ref=new ScenePlanPreview.Reference(pin.pinnedCommit(),pin.registryCatalogSha256(),pin.productionDependencySha256());
        AssetResolver resolver=key->{
            // Consult every registered version before a new component decision. Existing
            // typed pilot scenes retain the exact immutable legacy reference and receipt gates;
            // known cinematic/premium candidates are never substituted into an approved prototype.
            final RemotionReusableAssetRegistry.Asset asset;
            if (RemotionPremiumCandidateCatalog.eligible(source.episodeKey())) {
                try {
                    var decision=assets.libraryFirst(key);
                    if(!"REUSE_EXISTING_WITHOUT_MODIFICATION".equals(decision.resolution()))return null;
                    asset=decision.asset();
                } catch(IllegalArgumentException|IllegalStateException unavailable) {
                    return null;
                }
            } else asset=assets.resolveForEpisode(source.episodeKey(),key);
            if (asset==null || !"DIRECTOR_LOCKED_REUSE_ONLY".equals(asset.status())) return null;
            boolean pinned=pin.files().stream().anyMatch(f->asset.sourcePath().equals(f.path())
                    && asset.gitBlobSha().equals(f.expectedHistoricalBlobSha())
                    && asset.gitBlobSha().equals(f.observedGitBlobSha())
                    && "MATCH_DIRECTOR_REVIEWED_BASELINE".equals(f.status()));
            return pinned?new SourceAsset(asset.component(),asset.gitBlobSha(),asset.status()):null;
        };
        var result=ScenePlanPreview.prepare(packageId,source.sourceSha256(),spec,input,ref,false,true,resolver,predecessor);
        return new Prepared(new Preview(packageId,source.episodeKey(),shotKey,source.sourceSha256(),ready.readinessFingerprint(),
                pin.pinnedCommit(),pin.registryCatalogSha256(),pin.productionDependencySha256(),pin.files(),
                new VoiceIdentity(take,voice.revision(),voice.duration(),input.narrationSha256(),voice.audioSha(),
                        voice.audioBytes(),input.alignmentSha256(),true),result),spec,input,ref,resolver);
    }

    static boolean voiceMatches(VoiceMetadata voice, EpisodePackageImportService.ImportedShot shot,
                                EpisodePackageVoiceReadinessService.ShotReadiness current, UUID take) {
        return voice.matchingReceipt() && voice.revision()==current.revision() && take.equals(voice.takeId())
                && Objects.equals(voice.narration(),shot.narration()) && Objects.equals(voice.direction(),shot.voiceDirection())
                && voice.duration()!=null && current.measuredDurationSeconds()!=null
                && voice.duration().compareTo(current.measuredDurationSeconds())==0
                && SceneSpecIntake.sha(voice.audioSha()) && voice.audioBytes()!=null
                && voice.audioBytes()>0 && voice.audioBytes()<=25165824L
                && voice.alignment()!=null && !voice.alignment().isBlank();
    }
    private static Prepared blocked(EpisodePackageImportService.ImportedEpisode source,String shotKey,String reason) {
        return new Prepared(new Preview(source.packageId(),source.episodeKey(),shotKey,source.sourceSha256(),null,null,null,null,List.of(),null,
                ScenePlanPreview.blocked(reason)));
    }
}
