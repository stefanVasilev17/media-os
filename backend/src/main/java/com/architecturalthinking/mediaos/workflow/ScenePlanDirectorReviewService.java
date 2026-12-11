package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.io.IOException;
import java.io.OutputStream;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import static com.architecturalthinking.mediaos.workflow.ScenePlanDirectorReviewPolicy.*;

/** Internal review service; explicit default-off configuration wires the HTTP candidate.
 * No code path here dispatches a render, assembles a film, or modifies a voice Take.
 */
final class ScenePlanDirectorReviewService {
    /** Implement against the actual immutable admission, callback, native A/V and predecessor evidence.
     * Must also verify every locked predecessor's exact media and visual continuity.
     * Throw on missing evidence. A caller's hash or boolean is not evidence.
     */
    interface ProductionProofVerifier {
        Proof verify(Scope scope, Media media);
        void requireLockAudit(UUID auditId, UUID packageId, String shotKey, UUID renderId);
        void requireRevisionAudit(UUID auditId, UUID packageId, String shotKey, UUID renderId, UUID requestId);
        // Reconstruct from immutable package + exact approved voice, pinned assets and verified
        // predecessor state. For a rendered SHOT, also bind the revision/prototype to its receipt.
        ScenePlanVisualRevision.Context planningContext(Scope scope,String shotKey,Review rendered);
        // Inspect real render history, current admission and retry/supersession state. Fail closed.
        void requireNextAdmissionContext(Scope scope,String shotKey,ScenePlanVisualRevision.Draft latest,UUID requestId);
    }
    record PackageRow(String episodeKey,String sourceSha,String originalSource,int count) {}
    record LockResult(UUID renderId, int lockedCount, String nextShot, boolean complete) {}
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final MediaObjectStore store;
    private final EpisodePackageVoiceReadinessService readiness;
    private final TransactionTemplate tx;
    private final TransactionTemplate readTx;
    private final ProductionProofVerifier verifier;
    private final ScenePlanVisualRevisionLedger ledger;

    ScenePlanDirectorReviewService(JdbcClient jdbc, MediaObjectStore store,
            EpisodePackageVoiceReadinessService readiness, PlatformTransactionManager transactions,
            ProductionProofVerifier verifier, ScenePlanVisualRevisionLedger ledger,ObjectMapper mapper) {
        this.jdbc=Objects.requireNonNull(jdbc);this.store=Objects.requireNonNull(store);this.mapper=Objects.requireNonNull(mapper);
        this.readiness=Objects.requireNonNull(readiness);this.verifier=Objects.requireNonNull(verifier);
        this.ledger=Objects.requireNonNull(ledger);
        this.tx=new TransactionTemplate(Objects.requireNonNull(transactions));
        this.tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.tx.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);
        this.readTx=new TransactionTemplate(transactions);
        this.readTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.readTx.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        this.readTx.setReadOnly(true);
    }
    ScenePlanProductionProofVerifier.NextPreview nextPreview(UUID packageId,String shotKey){
        return readTx.execute(status->{
            var scope=readScope(jdbc,packageId,false);
            if(!(verifier instanceof ScenePlanProductionProofVerifier concrete))throw new IllegalStateException("PRODUCTION_PROOF_REQUIRED");
            return concrete.nextPreview(scope,shotKey);
        });
    }
    Review review(UUID packageId,String shotKey,UUID renderId){
        return tx.execute(status->prepare(packageId,shotKey,renderId));
    }
    LockResult lock(UUID packageId,String shotKey,UUID renderId,String expectedReviewSha256,
                    boolean explicitApproval,UUID serverAuditId){
        if(!explicitApproval||serverAuditId==null||!sha(expectedReviewSha256))
            throw new IllegalArgumentException("EXPLICIT_AUDITED_LOCK_REQUIRED");
        return tx.execute(status->{
            // Prepare from the same transactional snapshot as the write, never trust an old review DTO.
            prepareLaterMutation(shotKey);
            Review current=prepare(packageId,shotKey,renderId);
            confirm(current,expectedReviewSha256,explicitApproval);
            verifier.requireLockAudit(serverAuditId,packageId,shotKey,renderId);
            Scope before=scope(packageId);
            int inserted=jdbc.sql("""
                    insert into episode_director_shot_lock(package_id,shot_key,render_id)
                    values(:package,:shot,:render) on conflict(package_id,shot_key) do nothing
                    """).param("package",packageId).param("shot",shotKey).param("render",renderId).update();
            if(inserted!=1)throw new IllegalStateException("LOCK_ALREADY_EXISTS");
            int protectedRows=jdbc.sql("""
                    update remotion_render set video_retention_class='DIRECTOR_LOCKED',video_expires_at=null
                     where id=:render and status='SUCCEEDED' and video_sha256=:sha
                       and video_retention_class in ('DIRECTOR_REVIEW_PROTECTED','DIRECTOR_LOCKED')
                    """).param("render",renderId).param("sha",current.media().videoSha256()).update();
            if(protectedRows!=1)throw new IllegalStateException("RENDER_RETENTION_CHANGED");
            var actor=DirectorIdentity.requireDirector();
            if(jdbc.sql("""
                    insert into episode_scene_plan_lock_receipt(package_id,shot_key,render_id,audit_id,review_sha256,
                        predecessor_chain_sha256,video_sha256,director_issuer,director_subject)
                    values(:package,:shot,:render,:audit,:review,:chain,:video,:issuer,:subject)
                    """).param("package",packageId).param("shot",shotKey).param("render",renderId).param("audit",serverAuditId)
                    .param("review",current.reviewSha256()).param("chain",current.predecessorChainSha256()).param("video",current.media().videoSha256())
                    .param("issuer",actor.issuer()).param("subject",actor.subject()).update()!=1)throw new IllegalStateException("LOCK_RECEIPT_WRITE_FAILED");
            Scope after=scope(packageId);
            Progress progress=progress(after);
            if(progress.lockedCount()!=before.locks().size()+1
                    ||!after.locks().subList(0,before.locks().size()).equals(before.locks())
                    ||!after.locks().get(progress.lockedCount()-1).equals(new Lock(shotKey,renderId,current.media().videoSha256())))
                throw new IllegalStateException("LOCK_CHAIN_CHANGED");
            // The next shot is a selection, NOT a CPU authorization.
            return new LockResult(renderId,progress.lockedCount(),progress.nextShot(),progress.complete());
        });
    }
    /** Save a visual-only correction; no new voice request and no enqueue. */
    ScenePlanVisualRevision.Draft saveCorrection(UUID packageId,String shotKey,UUID renderId,
            ScenePlanVisualRevision.Request request,UUID serverAuditId){
        if(packageId==null||shotKey==null||renderId==null||request==null||request.requestId()==null||serverAuditId==null)
            throw new IllegalArgumentException("AUDITED_REVISION_REQUIRED");
        return tx.execute(status->{
            prepareLaterMutation(shotKey);
            Scope before=scope(packageId);
            verifier.requireRevisionAudit(serverAuditId,packageId,shotKey,renderId,request.requestId());
            var existing=ledger.find(packageId,request.requestId());
            if(existing!=null){
                if(!existing.shotKey().equals(shotKey)||!existing.parentRenderId().equals(renderId)||!existing.request().equals(request))
                    throw new IllegalArgumentException("REVISION_REQUEST_ID_REUSED");
                return existing; // exact idempotent readback, not a second write
            }
            Review current=prepare(packageId,shotKey,renderId);
            var context=verifier.planningContext(before,shotKey,current);
            var latest=ledger.latest(packageId,shotKey);
            var draft=ScenePlanVisualRevision.revise(before,current,context,latest,request);
            var actor=DirectorIdentity.requireDirector();
            ledger.append(draft,actor.issuer(),actor.subject(),serverAuditId);
            return draft;
        });
    }
    /** Owner-scoped append-only history; no mutation or media read. */
    List<ScenePlanVisualRevision.Draft> revisionHistory(UUID packageId,String shotKey){
        if(packageId==null||shotKey==null||!shotKey.matches("SHOT(0[1-9]|[1-3][0-9]|40)"))
            throw new IllegalArgumentException("INVALID_SHOT_IDENTITY");
        return tx.execute(status->{
            Scope current=scope(packageId);
            if(Integer.parseInt(shotKey.substring(4))>current.shotCount())throw new IllegalArgumentException("UNKNOWN_SHOT");
            return ledger.history(packageId,shotKey);
        });
    }
    /** Compile queue input INSIDE the recovered admission transaction, not in an independent
     * transaction that releases package/CPU-lane locks before enqueue. The actual caller must
     * own the shared CPU lane, verify consent, consume budget and persist the job atomically.
     * This method never creates an authorization or dispatches a render. */
    ScenePlanVisualRevision.AdmissionPlan prepareNextPlanInAdmissionTransaction(UUID packageId,UUID requestId,ScenePlanVisualRevision.PrototypeReceipt verifiedPrototype){
        if(!TransactionSynchronizationManager.isActualTransactionActive()
                ||!Integer.valueOf(java.sql.Connection.TRANSACTION_SERIALIZABLE).equals(
                TransactionSynchronizationManager.getCurrentTransactionIsolationLevel())
                ||TransactionSynchronizationManager.isCurrentTransactionReadOnly())
            throw new IllegalStateException("SERIALIZABLE_ADMISSION_TRANSACTION_REQUIRED");
        Scope current=scope(packageId);
        String shot=progress(current).nextShot();
        if(shot==null||current.activeWork()||current.existingFilm()||current.legacyApproval())
            throw new IllegalStateException("NEXT_ADMISSION_BLOCKED");
        var latest=ledger.latest(packageId,shot);
        verifier.requireNextAdmissionContext(current,shot,latest,requestId);
        var context=verifier.planningContext(current,shot,null);
        verifyPlanningVoice(current,shot,context);
        return ScenePlanVisualRevision.compileNext(current,context,latest,verifiedPrototype);
    }
    private void verifyPlanningVoice(Scope scope,String shot,ScenePlanVisualRevision.Context context){
        var report=readiness.report(scope.packageId());
        var voice=report.shots().stream().filter(s->shot.equals(s.shotKey())).findFirst().orElseThrow();
        var input=context.input();
        if(!scope.packageId().equals(report.packageId())||!scope.episodeKey().equals(report.episodeKey())
                ||!scope.sourceSha256().equals(report.sourceSha256())||!voice.approvedCurrentRevision()
                ||voice.unresolvedPaidRequest()||!"VOICE_READY".equals(voice.status())
                ||!"HEAR_SEE_CUES_VERIFIED".equals(voice.timingStatus())||!voice.blockers().isEmpty()
                ||voice.verifiedCues().isEmpty()||!input.takeId().toString().equals(voice.selectedTakeId())
                ||input.revision()!=voice.revision()||voice.measuredDurationSeconds()==null
                ||input.measuredSeconds().compareTo(voice.measuredDurationSeconds())!=0
                ||!input.verifiedCues().equals(voice.verifiedCues().stream().map(c->new DeterministicScenePlanner.Cue(
                    c.beatId(),java.math.BigDecimal.valueOf(c.startSeconds()),java.math.BigDecimal.valueOf(c.endSeconds()))).toList()))
            throw new IllegalStateException("VOICE_OR_CUE_DRIFT");
    }
    private void prepareLaterMutation(String shot){
        if("SHOT01".equals(shot))return;
        if(shot==null||!shot.matches("SHOT(0[2-9]|[1-3][0-9]|40)")
                ||!(verifier instanceof ScenePlanProductionProofVerifier concrete))throw new IllegalStateException("CONTINUED_MUTATION_NOT_AVAILABLE");
        concrete.requireContinuityRelease();
        jdbc.sql("set local lock_timeout='3s'").update();
        jdbc.sql("lock table remotion_render, episode_director_film_job, episode_reel, episode_reel_vertical in share row exclusive mode").update();
        ScenePlanVoiceAccess.freezeCurrentIdentity(jdbc);
        if(!ScenePlanCpuLane.tryLock(jdbc))throw new IllegalStateException("SHARED_CPU_LANE_BUSY");
    }
    private Review prepare(UUID packageId,String shotKey,UUID renderId){
        if(packageId==null||renderId==null||shotKey==null)throw new IllegalArgumentException("MISSING_IDENTITY");
        Scope scope=scope(packageId);
        Progress progress=progress(scope);
        if(scope.existingFilm()||scope.activeWork()||scope.legacyApproval()||!shotKey.equals(progress.nextShot()))
            throw new IllegalStateException("SHOT_NOT_AVAILABLE_FOR_REVIEW");
        Media media=loadMedia(scope,shotKey,renderId);
        var report=readiness.report(packageId);
        var voice=report.shots().stream().filter(s->shotKey.equals(s.shotKey())).findFirst().orElseThrow();
        if(!packageId.equals(report.packageId())||!scope.episodeKey().equals(report.episodeKey())
                ||!scope.sourceSha256().equals(report.sourceSha256())||!voice.approvedCurrentRevision()
                ||voice.unresolvedPaidRequest()||!"VOICE_READY".equals(voice.status())
                ||!"HEAR_SEE_CUES_VERIFIED".equals(voice.timingStatus())||!voice.blockers().isEmpty()
                ||voice.verifiedCues().isEmpty()||!media.voiceTakeId().toString().equals(voice.selectedTakeId())
                ||media.scriptRevision()!=voice.revision())throw new IllegalStateException("VOICE_OR_CUE_DRIFT");
        var recorded=ScenePlanWorkerReceiptStore.requireRecorded(jdbc,mapper,media);
        var proof=verifier.verify(scope,media);
        // JSON wire hash and deterministic plan fingerprint are different identities.
        ScenePlanWorkerReceipt.verifyReviewBinding(recorded.planFingerprint(),recorded.receiptSha256(),proof);
        Review result=ScenePlanDirectorReviewPolicy.review(scope,media,proof);
        var latest=ledger.latest(packageId,shotKey);
        ScenePlanVisualRevision.reviewedPlan(scope,result,verifier.planningContext(scope,shotKey,result),latest);
        verifyBytes(media);
        return result;
    }
    Scope scope(UUID packageId){return readScope(jdbc,packageId,true);}
    /** The same owner and source checks, without row locks, for read-only previews. */
    static Scope readScope(JdbcClient jdbc,UUID packageId,boolean lockRow){
        var actor=DirectorIdentity.requireDirector();
        // Lock the owner-scoped aggregate before the render row. No writes to protected episodes.
        PackageRow p=jdbc.sql("""
                select episode_key,source_sha256,original_source_text,shot_count
                  from episode_package_import where id=:package and director_issuer=:issuer
                    and director_subject=:subject
                """+(lockRow?" for update":"")).param("package",packageId).param("issuer",actor.issuer()).param("subject",actor.subject())
                .query((rs,n)->new PackageRow(rs.getString(1),rs.getString(2),rs.getString(3),rs.getInt(4)))
                .optional().orElseThrow(()->new IllegalStateException("PACKAGE_NOT_FOUND"));
        if(!SceneProductionPreflight.eligible(p.episodeKey())||!p.sourceSha().equals(EpisodePackageValidator.sha256(p.originalSource())))
            throw new IllegalStateException("PROTECTED_OR_CHANGED_PACKAGE");
        List<Lock> locks=jdbc.sql("""
                select l.shot_key,l.render_id,r.video_sha256 from episode_director_shot_lock l
                join remotion_render r on r.id=l.render_id where l.package_id=:package order by l.shot_key
                """).param("package",packageId).query((rs,n)->new Lock(rs.getString(1),rs.getObject(2,UUID.class),rs.getString(3))).list();
        boolean film=jdbc.sql("select exists(select 1 from episode_director_film where package_id=:package)")
                .param("package",packageId).query(Boolean.class).single();
        boolean active=jdbc.sql("""
                select exists(select 1 from remotion_render where status in ('QUEUED','RUNNING'))
                    or exists(select 1 from episode_director_film_job where status in ('QUEUED','RUNNING'))
                    or exists(select 1 from episode_reel where state in ('QUEUED','RUNNING'))
                    or exists(select 1 from episode_reel_vertical where state in ('QUEUED','RUNNING'))
                """)
                .query(Boolean.class).single();
        boolean legacy=jdbc.sql("""
                select exists(select 1 from episode_factory_production_run where package_id=:package)
                """).param("package",packageId).query(Boolean.class).single();
        return new Scope(packageId,p.episodeKey(),p.sourceSha(),p.count(),List.copyOf(locks),film,active,legacy);
    }
    private Media loadMedia(Scope scope,String shot,UUID renderId){return readMedia(jdbc,scope,shot,renderId,true);}
    /** Internal read-only use still requires an owner-checked scope and exact render/voice identity. */
    static Media readMedia(JdbcClient jdbc,Scope scope,String shot,UUID renderId,boolean lockRow){
        return jdbc.sql("""
                select r.id,r.video_object_key,r.video_sha256,r.video_object_bytes,r.duration_in_frames,
                       r.input_props->>'expectedSourceCommit' as source_commit,t.id as take_id,
                       rev.revision,rev.narration,t.audio_sha256,t.generated_alignment::text as alignment_json,
                       r.input_props->>'narrationSha256' as narration_sha
                  from episode_package_shot s
                  join remotion_render r on r.id=:render
                  join lateral (select revision,narration,voice_direction from episode_package_shot_revision
                    where shot_id=s.id order by revision desc limit 1) rev on true
                  join lateral (select take_id from episode_package_voice_choice
                    where shot_id=s.id and revision=rev.revision order by selected_at desc,id desc limit 1) chosen on true
                  join episode_package_voice_take t on t.id=chosen.take_id and t.shot_id=s.id and t.revision=rev.revision
                 where s.package_id=:package and s.shot_key=:shot
                   and r.project_id='11111111-1111-1111-1111-111111111111'::uuid
                   and r.composition_id='AT-FACTORY-SCENE-PLAN' and r.status='SUCCEEDED' and r.profile='REVIEW'
                   and r.width=1920 and r.height=1080 and r.fps=30 and r.video_data is null
                   and r.video_storage_verified_at is not null
                   and r.video_retention_class in ('DIRECTOR_REVIEW_PROTECTED','DIRECTOR_LOCKED')
                   and r.input_props->>'packageId'=:packageText and r.input_props->>'episodeKey'=:episode
                   and r.input_props->>'shotKey'=:shot and r.input_props->>'sourceSha256'=:source
                   and r.input_props->'previewOnly'='false'::jsonb and r.input_props->'directorCpuApproved'='true'::jsonb
                   and rev.narration=s.original_narration and rev.voice_direction=s.original_voice_direction
                   and t.id::text=r.input_props->>'voiceTakeId' and rev.revision::text=r.input_props->>'scriptRevision'
                   and t.audio_sha256=r.input_props->>'audioSha256' and ceil(t.duration_seconds*30)=r.duration_in_frames
                   and t.storage_status='OBJECT_VERIFIED' and t.audio is null
                   and t.audio_object_key like 'mediaos/media/voice/v1/%' and t.audio_size_bytes between 1 and 25165824
                   and t.generated_alignment is not null and t.generated_alignment<>'{}'::jsonb
                   and not exists(select 1 from episode_package_voice_request q where q.shot_id=s.id and q.status in ('IN_FLIGHT','UNCERTAIN'))
                   and exists(select 1 from episode_package_voice_request q where q.shot_id=s.id and q.revision=rev.revision
                     and q.status='COMPLETED' and q.completed_at is not null and q.provider_request_id=t.provider_request_id
                     and q.narration_sha256=r.input_props->>'narrationSha256' and q.uploaded_object_key=t.audio_object_key
                     and q.uploaded_object_sha256=t.audio_sha256 and q.uploaded_object_bytes=t.audio_size_bytes)
                """+(lockRow?" for update of r":"")).param("render",renderId).param("package",scope.packageId()).param("shot",shot)
                .param("packageText",scope.packageId().toString()).param("episode",scope.episodeKey()).param("source",scope.sourceSha256())
                .query((rs,n)->{
                    String narration=rs.getString("narration"),hash=rs.getString("narration_sha");
                    if(!EpisodePackageValidator.sha256(narration).equals(hash))throw new IllegalStateException("NARRATION_HASH_MISMATCH");
                    return new Media(scope.packageId(),scope.episodeKey(),scope.sourceSha256(),shot,rs.getObject("id",UUID.class),
                            rs.getString("video_object_key"),rs.getString("video_sha256"),rs.getLong("video_object_bytes"),
                            rs.getInt("duration_in_frames"),rs.getString("source_commit"),rs.getObject("take_id",UUID.class),
                            rs.getInt("revision"),hash,rs.getString("audio_sha256"),EpisodePackageValidator.sha256(rs.getString("alignment_json")));
                }).optional().orElseThrow(()->new IllegalStateException("RENDER_OR_VOICE_LINEAGE_NOT_VERIFIED"));
    }
    private void verifyBytes(Media media){verifyBytes(store,media);}
    static void verifyBytes(MediaObjectStore store,Media media){
        try {
            var digest=MessageDigest.getInstance("SHA-256");
            try(var out=new DigestOutputStream(OutputStream.nullOutputStream(),digest)){
                store.streamVideoRange(media.objectKey(),media.videoSha256(),media.bytes(),0,media.bytes()-1,out);
            }
            if(!HexFormat.of().formatHex(digest.digest()).equals(media.videoSha256()))
                throw new IllegalStateException("VIDEO_BYTE_HASH_MISMATCH");
        }catch(IOException|NoSuchAlgorithmException failure){throw new IllegalStateException("VIDEO_READBACK_FAILED",failure);}
    }
}
