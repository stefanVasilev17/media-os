package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import java.util.*;
import static com.architecturalthinking.mediaos.workflow.ScenePlanDirectorReviewPolicy.*;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;

/** Concrete receipt-backed verifier. Later SHOTs may be inspected through the read-only
 * LOCK prefix, but mutation/admission remains first-SHOT only until the worker is integrated. */
final class ScenePlanProductionProofVerifier implements ScenePlanDirectorReviewService.ProductionProofVerifier {
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final EpisodePackageScenePlanningService planning;
    private final ScenePlanVisualRevisionLedger ledger;
    private final MediaObjectStore objects;
    private final String commit,verifiedCommit;
    @org.springframework.beans.factory.annotation.Value("${mediaos.scene-plan.continuity-verified-commit:}") private String continuityVerifiedCommit;
    ScenePlanProductionProofVerifier(JdbcClient jdbc,ObjectMapper mapper,EpisodePackageScenePlanningService planning,
            ScenePlanVisualRevisionLedger ledger,MediaObjectStore objects,String commit,String verifiedCommit){
        this.jdbc=jdbc;this.mapper=mapper;this.planning=planning;this.ledger=ledger;this.objects=objects;
        this.commit=commit;this.verifiedCommit=verifiedCommit;
    }
    void requireRelease(){
        if(commit==null||!commit.matches("[a-f0-9]{40}")||!commit.equals(verifiedCommit))throw blocked("NATIVE_RELEASE_NOT_VERIFIED");
    }
    /** Every prefix element is derived from the owner-scoped database and private media.
     * This is a read-only evidence path, NOT a CPU admission or native pixel attestation. */
    record LockedEvidence(Predecessor predecessor, Review review, ContinuedPlan wire) {}
    private record LockedReceipt(UUID audit,String review,String chain,String video) {}
    List<LockedEvidence> verifiedLockedPrefix(Scope scope){
        requireRelease();progress(scope);
        if(scope.legacyApproval()||scope.activeWork())throw blocked("PRODUCTION_SCOPE_BLOCKED");
        var isolation=org.springframework.transaction.support.TransactionSynchronizationManager.getCurrentTransactionIsolationLevel();
        if(!org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()
                ||(!Integer.valueOf(java.sql.Connection.TRANSACTION_REPEATABLE_READ).equals(isolation)
                && !Integer.valueOf(java.sql.Connection.TRANSACTION_SERIALIZABLE).equals(isolation)))
            throw blocked("LOCKED_PREFIX_TRANSACTION_REQUIRED");
        var actor=com.architecturalthinking.mediaos.system.DirectorIdentity.requireDirector();
        List<LockedEvidence> result=new ArrayList<>();
        Predecessor previous=null;
        for(int i=0;i<scope.locks().size();i++){
            var lock=scope.locks().get(i);
            // Historical prefix used ONLY to recompute the review that existed before this LOCK.
            Scope before=new Scope(scope.packageId(),scope.episodeKey(),scope.sourceSha256(),scope.shotCount(),
                    List.copyOf(scope.locks().subList(0,i)),false,false,false);
            var saved=jdbc.sql("""
                    select c.audit_id,c.review_sha256,c.predecessor_chain_sha256,c.video_sha256
                      from episode_scene_plan_lock_receipt c
                      join episode_director_shot_lock l on l.package_id=c.package_id and l.shot_key=c.shot_key and l.render_id=c.render_id
                      join episode_package_import p on p.id=c.package_id
                      join remotion_render r on r.id=c.render_id
                     where c.package_id=:package and c.shot_key=:shot and c.render_id=:render
                       and p.director_issuer=:issuer and p.director_subject=:subject
                       and p.episode_key=:episode and p.source_sha256=:source
                       and c.director_issuer=p.director_issuer and c.director_subject=p.director_subject
                       and r.status='SUCCEEDED' and r.video_retention_class='DIRECTOR_LOCKED' and r.video_expires_at is null
                       and r.video_storage_verified_at is not null and r.video_sha256=c.video_sha256
                    """).param("package",scope.packageId()).param("shot",lock.shotKey()).param("render",lock.renderId())
                    .param("issuer",actor.issuer()).param("subject",actor.subject()).param("episode",scope.episodeKey()).param("source",scope.sourceSha256())
                    .query((rs,n)->new LockedReceipt(rs.getObject(1,UUID.class),rs.getString(2),rs.getString(3),rs.getString(4)))
                    .optional().orElseThrow(()->blocked("IMMUTABLE_LOCK_RECEIPT_REQUIRED"));
            ScenePlanAdmissionReceiptStore.requireAudit(jdbc,saved.audit(),scope.packageId(),lock.shotKey(),"lock");
            if(!lock.videoSha256().equals(saved.video())||!chainSha256(before).equals(saved.chain()))throw blocked("LOCK_RECEIPT_CHAIN_DRIFT");
            var media=ScenePlanDirectorReviewService.readMedia(jdbc,scope,lock.shotKey(),lock.renderId(),false);
            var props=ScenePlanAdmissionReceiptStore.requireRecorded(jdbc,mapper,scope.packageId(),lock.shotKey(),lock.renderId());
            if(!lock.videoSha256().equals(media.videoSha256())||!commit.equals(media.sourceCommit())
                    ||!commit.equals(text(props,"expectedSourceCommit"))
                    ||!media.voiceTakeId().toString().equals(text(props,"voiceTakeId"))
                    ||!media.narrationSha256().equals(text(props,"narrationSha256"))
                    ||!media.audioSha256().equals(text(props,"audioSha256"))
                    ||!media.alignmentSha256().equals(text(props,"alignmentMetadataSha256"))
                    ||!props.path("scriptRevision").isIntegralNumber()||props.path("scriptRevision").intValue()!=media.scriptRevision()
                    ||!props.path("durationInFrames").isIntegralNumber()||props.path("durationInFrames").intValue()!=media.frames()
                    ||!props.path("audioBytes").isIntegralNumber()||!props.path("audioBytes").canConvertToLong()
                    ||!ScenePlanExecutionContract.REFERENCE.equals(text(props,"referenceCommit")))throw blocked("LOCKED_ADMISSION_IDENTITY_DRIFT");
            var latest=ledger.latest(scope.packageId(),lock.shotKey());
            if(!Objects.equals(latest==null?null:latest.revisionSha256(),nullable(props,"visualRevisionSha256")))throw blocked("LOCKED_REVISION_DRIFT");
            byte[] raw=text(props,"scenePlanJson").getBytes(java.nio.charset.StandardCharsets.UTF_8);
            String wireSha=text(props,"scenePlanSha256");
            if(raw.length>64000||!ScenePlanExecutionContract.digest(raw).equals(wireSha))throw blocked("LOCKED_PLAN_WIRE_DRIFT");
            ContinuedPlan wire=null;Plan plan;
            try{
                if(previous==null){
                    if(!"ADMITTED_SCENE_PLAN_V1".equals(text(props,"scope")))throw blocked("LOCKED_INITIAL_WIRE_SCOPE");
                    plan=strictReader(Plan.class).readValue(raw);ScenePlanExecutionContract.verifyPlan(plan);
                }else{
                    if(!CONTINUITY_SCOPE.equals(text(props,"scope")))throw blocked("LOCKED_CONTINUITY_WIRE_SCOPE");
                    wire=strictReader(ContinuedPlan.class).readValue(raw);
                    ScenePlanExecutionContract.verifyContinuedPlan(wire);
                    requirePrefixProps(props,result);
                    if(!scope.episodeKey().equals(wire.episodeKey())||!lock.shotKey().equals(wire.shotKey())
                            ||!previous.equals(wire.predecessor()))throw blocked("LOCKED_PREDECESSOR_WIRE_DRIFT");
                    plan=wire.plan();
                }
            }catch(java.io.IOException invalid){throw blocked("LOCKED_PLAN_INVALID");}
            if(plan.durationInFrames()!=media.frames())throw blocked("LOCKED_PLAN_CLOCK_DRIFT");
            var recorded=ScenePlanWorkerReceiptStore.requireRecorded(jdbc,mapper,media);
            if(!plan.fingerprint().equals(recorded.planFingerprint()))throw blocked("LOCKED_WORKER_PLAN_DRIFT");
            var review=ScenePlanDirectorReviewPolicy.review(before,media,new Proof(media,plan.fingerprint(),recorded.receiptSha256(),chainSha256(before)));
            if(!review.reviewSha256().equals(saved.review())||!review.predecessorChainSha256().equals(saved.chain()))throw blocked("LOCKED_REVIEW_DIGEST_DRIFT");
            // Require the real private video AND exact original approved audio, not object metadata alone.
            ScenePlanDirectorReviewService.verifyBytes(objects,media);
            var audio=ScenePlanVoiceAccess.requireLocked(jdbc,new ScenePlanVoiceAccess.Identity(scope.packageId(),scope.episodeKey(),scope.sourceSha256(),
                    media.voiceTakeId(),media.scriptRevision(),media.narrationSha256(),media.audioSha256(),props.path("audioBytes").longValue(),media.alignmentSha256(),media.frames()),
                    lock.shotKey(),lock.renderId(),new java.math.BigDecimal(text(props,"measuredSeconds")));
            objects.downloadVerified(audio.objectKey(),audio.sha256(),audio.bytes());
            int phase=previous==null?0:Math.addExact(previous.phaseOffset(),previous.plan().durationInFrames()-1);
            previous=new Predecessor(lock.shotKey(),lock.renderId(),media.videoSha256(),saved.review(),wireSha,phase,plan);
            // A terminal lock is never a predecessor to another SHOT.
            if(i+1<scope.shotCount())predecessorStateSha256(previous);
            result.add(new LockedEvidence(previous,review,wire));
        }
        return List.copyOf(result);
    }
    private com.fasterxml.jackson.databind.ObjectReader strictReader(Class<?> type){
        return mapper.readerFor(type).with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .with(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
    }
    /** Owner-scoped, byte-verified next plan. No enqueue, no correction persistence, no worker lease. */
    record NextPreview(String status,EpisodePackageScenePlanningService.Preview preview,ContinuedPlan continuedWire,
                       String lockChainSha256,int lockedCount,boolean canQueueRender,List<String> blockers) {}
    NextPreview nextPreview(Scope scope,String shot){
        requireRelease();var progress=progress(scope);
        if(progress.complete()||!Objects.equals(progress.nextShot(),shot)||scope.activeWork()||scope.existingFilm()||scope.legacyApproval())
            throw blocked("PRODUCTION_SCOPE_BLOCKED");
        var locked=verifiedLockedPrefix(scope);
        Predecessor predecessor=locked.isEmpty()?null:locked.getLast().predecessor();
        var pc=planning.productionContext(scope,shot,predecessor);
        var v=pc.preview().voice();var plan=pc.preview().result().plan();
        ScenePlanExecutionContract.verifyPlan(plan);
        var audio=ScenePlanVoiceAccess.requireNextPreview(jdbc,new ScenePlanVoiceAccess.Identity(scope.packageId(),scope.episodeKey(),scope.sourceSha256(),
                v.takeId(),v.revision(),v.narrationSha256(),v.audioSha256(),v.audioBytes(),v.alignmentMetadataSha256(),plan.durationInFrames()),scope,shot,v.measuredSeconds());
        objects.downloadVerified(audio.objectKey(),audio.sha256(),audio.bytes());
        var ctx=pc.context();
        ContinuedPlan wire=predecessor==null?null:new DeterministicScenePlanner().compileContinued(ctx.spec(),ctx.input(),ctx.resolver(),predecessor);
        if(wire!=null&&!wire.plan().equals(plan))throw blocked("CONTINUED_PREVIEW_DRIFT");
        // Do not hand a preview to the write path as a queue token. Current V1 write routes remain unchanged.
        return new NextPreview("VERIFIED_SOURCE_PREVIEW_ONLY",pc.preview(),wire,chainSha256(scope),locked.size(),false,
                List.of("PROTOTYPE_BYTES_AND_EXPLICIT_DIRECTOR_CONSENT_REQUIRED","GENERIC_ADMISSION_AND_NATIVE_SEAMS_NOT_VERIFIED"));
    }
    void requireContinuityRelease(){
        requireRelease();
        if(!commit.equals(continuityVerifiedCommit))throw blocked("NATIVE_CONTINUITY_RELEASE_NOT_VERIFIED");
    }
    record WriteContext(EpisodePackageScenePlanningService.ProductionContext planning,List<LockedEvidence> prefix) {}
    WriteContext currentWriteContext(Scope scope,String shot){
        requireRelease();
        if(!Objects.equals(progress(scope).nextShot(),shot)||scope.activeWork()||scope.existingFilm()||scope.legacyApproval())
            throw blocked("PRODUCTION_SCOPE_BLOCKED");
        if("SHOT01".equals(shot)){
            if(!scope.locks().isEmpty())throw blocked("PREDECESSOR_VISUAL_CONTINUITY_NOT_VERIFIED");
            return new WriteContext(planning.productionContext(scope,shot),List.of());
        }
        requireContinuityRelease();
        var prefix=verifiedLockedPrefix(scope);
        if(prefix.isEmpty())throw blocked("PREDECESSOR_LOCK_REQUIRED");
        return new WriteContext(planning.productionContext(scope,shot,prefix.getLast().predecessor()),prefix);
    }
    EpisodePackageScenePlanningService.ProductionContext current(Scope scope,String shot){
        return currentWriteContext(scope,shot).planning();
    }
    // The full compact prefix is persisted in the same immutable admission receipt as the wire.
    record PrefixLock(String shotKey,UUID renderId,String videoSha256,String reviewSha256,String planWireSha256) {}
    static List<PrefixLock> prefixProof(List<LockedEvidence> prefix){
        return prefix.stream().map(x->{var p=x.predecessor();return new PrefixLock(p.shotKey(),p.renderId(),p.videoSha256(),p.reviewSha256(),p.planWireSha256());}).toList();
    }
    void requirePrefixProps(JsonNode props,List<LockedEvidence> prefix){
        var expected=mapper.valueToTree(prefixProof(prefix));
        if(!expected.equals(props.path("predecessorLocks")))throw blocked("ADMISSION_LOCK_PREFIX_DRIFT");
    }
    @Override public Proof verify(Scope scope,Media media){
        var context=currentWriteContext(scope,media.shotKey());
        var pc=context.planning();
        var props=ScenePlanAdmissionReceiptStore.requireRecorded(jdbc,mapper,scope.packageId(),media.shotKey(),media.renderId());
        if(pc.context().predecessor()!=null)requirePrefixProps(props,context.prefix());
        var proof=verifyRender(scope,media,pc,props);
        // Voice object byte readback; existing review service separately streams MP4 bytes.
        var voice=pc.preview().voice();
        var identity=new ScenePlanVoiceAccess.Identity(scope.packageId(),scope.episodeKey(),scope.sourceSha256(),
                voice.takeId(),voice.revision(),voice.narrationSha256(),voice.audioSha256(),voice.audioBytes(),voice.alignmentMetadataSha256(),media.frames());
        var audio=pc.context().predecessor()==null?ScenePlanVoiceAccess.requireCurrent(jdbc,identity):
                ScenePlanVoiceAccess.requireNextPreview(jdbc,identity,scope,media.shotKey(),voice.measuredSeconds());
        objects.downloadVerified(audio.objectKey(),audio.sha256(),audio.bytes());
        return proof;
    }
    private Proof verifyRender(Scope scope,Media media,EpisodePackageScenePlanningService.ProductionContext pc,JsonNode props){
        var v=pc.preview().voice();
        if(!commit.equals(media.sourceCommit())||!commit.equals(text(props,"expectedSourceCommit"))
                ||!scope.packageId().equals(media.packageId())||!scope.episodeKey().equals(media.episodeKey())||!scope.sourceSha256().equals(media.sourceSha256())
                ||!v.takeId().equals(media.voiceTakeId())||v.revision()!=media.scriptRevision()||!v.narrationSha256().equals(media.narrationSha256())
                ||!v.audioSha256().equals(media.audioSha256())||!v.alignmentMetadataSha256().equals(media.alignmentSha256())
                ||!v.takeId().toString().equals(text(props,"voiceTakeId"))||!v.narrationSha256().equals(text(props,"narrationSha256"))
                ||!v.audioSha256().equals(text(props,"audioSha256"))||!v.alignmentMetadataSha256().equals(text(props,"alignmentMetadataSha256"))
                ||v.measuredSeconds().compareTo(new java.math.BigDecimal(text(props,"measuredSeconds")))!=0
                ||!props.path("scriptRevision").isIntegralNumber()||props.path("scriptRevision").intValue()!=v.revision()
                ||!props.path("audioBytes").isIntegralNumber()||props.path("audioBytes").longValue()!=v.audioBytes()
                ||!ScenePlanExecutionContract.REFERENCE.equals(pc.preview().referenceCommit())
                ||!pc.preview().referenceCommit().equals(text(props,"referenceCommit"))
                ||!pc.preview().referenceDependencySha256().equals(text(props,"referenceDependencySha256"))
                ||!pc.preview().catalogSha256().equals(text(props,"catalogSha256"))
                ||!(pc.context().predecessor()==null?"ADMITTED_SCENE_PLAN_V1":CONTINUITY_SCOPE).equals(text(props,"scope")))throw blocked("ADMISSION_VOICE_RELEASE_OR_REFERENCE_DRIFT");
        var ctx=renderContext(scope,pc,props);
        var planner=new DeterministicScenePlanner();
        ContinuedPlan continued=ctx.predecessor()==null?null:planner.compileContinued(ctx.spec(),ctx.input(),ctx.resolver(),ctx.predecessor());
        Plan plan=continued==null?planner.compile(ctx.spec(),ctx.input(),ctx.resolver()):continued.plan();
        if(continued!=null)ScenePlanExecutionContract.verifyContinuedPlan(continued);
        ScenePlanExecutionContract.verifyPlan(plan);
        if(plan.durationInFrames()!=media.frames()||!props.path("durationInFrames").isIntegralNumber()||props.path("durationInFrames").intValue()!=media.frames()
                ||!props.path("maximumFrames").isIntegralNumber()||props.path("maximumFrames").intValue()<media.frames()
                ||props.path("maximumFrames").intValue()>ScenePlanExecutionContract.MAX_FRAMES)throw blocked("ADMISSION_CLOCK_OR_BUDGET_DRIFT");
        try{
            String json=text(props,"scenePlanJson");
            if(continued==null){
                Plan stored=strictReader(Plan.class).readValue(json);
                if(!plan.equals(stored))throw blocked("RECOMPILED_PLAN_MISMATCH");
            }else{
                ContinuedPlan stored=strictReader(ContinuedPlan.class).readValue(json);
                if(!continued.equals(stored))throw blocked("RECOMPILED_CONTINUITY_WIRE_MISMATCH");
            }
        }catch(java.io.IOException invalid){throw blocked("STORED_PLAN_INVALID");}
        var receipt=ScenePlanWorkerReceiptStore.requireRecorded(jdbc,mapper,media);
        if(!plan.fingerprint().equals(receipt.planFingerprint()))throw blocked("WORKER_PLAN_MISMATCH");
        return new Proof(media,plan.fingerprint(),receipt.receiptSha256(),chainSha256(scope));
    }
    private ScenePlanVisualRevision.Context renderContext(Scope scope,EpisodePackageScenePlanningService.ProductionContext pc,JsonNode props){
        var original=pc.context();String revision=nullable(props,"visualRevisionSha256");String selected=text(props,"selectedPrototypeSha256");
        var hashes=hashes(props.path("candidatePrototypeSha256s"));
        if(!sha(selected)||!hashes.contains(selected))throw blocked("ADMISSION_PROTOTYPE_SELECTION_INVALID");
        if(revision==null){
            if(!pc.originalPrototypeHashes().equals(hashes)||!original.spec().selectedPrototypeSha256().equals(selected)||!pc.preview().result().previewSha256().equals(text(props,"previewSha256")))throw blocked("ORIGINAL_PREVIEW_DRIFT");
            return original;
        }
        var draft=ledger.history(scope.packageId(),original.input().shotKey()).stream().filter(d->revision.equals(d.revisionSha256())).findFirst().orElseThrow(()->blocked("RENDER_REVISION_NOT_RECORDED"));
        var planned=ScenePlanVisualRevision.compileNext(scope,original,draft,new ScenePlanVisualRevision.PrototypeReceipt(revision,new SceneSpecIntake.PrototypeSelection(hashes,selected)));
        if(!revisionPreview(pc,planned,hashes).equals(text(props,"previewSha256")))throw blocked("REVISION_PREVIEW_DRIFT");
        return new ScenePlanVisualRevision.Context(original.packageId(),original.sourceSha256(),original.chainSha256(),planned.spec(),original.input(),original.declaredAssets(),original.resolver(),revision,original.predecessor());
    }
    static String revisionPreview(EpisodePackageScenePlanningService.ProductionContext pc,ScenePlanVisualRevision.AdmissionPlan plan,List<String> candidates){
        var fields=new ArrayList<>(List.of("mediaos.scene-plan.revision-preview.v1",pc.preview().referenceCommit(),pc.preview().catalogSha256(),pc.preview().referenceDependencySha256(),plan.packageId().toString(),plan.sourceSha256(),plan.shotKey(),plan.chainSha256(),plan.revisionSha256(),plan.plan().fingerprint()));fields.addAll(candidates);
        return digest(fields);
    }
    @Override public ScenePlanVisualRevision.Context planningContext(Scope scope,String shot,Review rendered){
        var pc=current(scope,shot);
        if(rendered==null)return pc.context();
        var props=ScenePlanAdmissionReceiptStore.requireRecorded(jdbc,mapper,scope.packageId(),shot,rendered.media().renderId());
        return renderContext(scope,pc,props);
    }
    @Override public void requireLockAudit(UUID audit,UUID pkg,String shot,UUID render){requireCurrentAudit(audit,pkg,shot,"lock");}
    @Override public void requireRevisionAudit(UUID audit,UUID pkg,String shot,UUID render,UUID request){requireCurrentAudit(audit,pkg,shot,"correction");}
    void requireCurrentAudit(UUID audit,UUID pkg,String shot,String operation){
        ScenePlanAdmissionReceiptStore.requireCurrentAudit(jdbc,audit,pkg,shot,operation);
    }
    @Override public void requireNextAdmissionContext(Scope scope,String shot,ScenePlanVisualRevision.Draft latest,UUID request){
        var context=currentWriteContext(scope,shot);
        var pc=context.planning();
        // Every old row must have immutable admission + worker evidence. No implicit retry of failures.
        var rows=jdbc.sql("""
                select id,status,video_object_key,video_sha256,video_object_bytes,duration_in_frames,
                       input_props->>'shotKey',input_props->>'renderRequestId',input_props->>'visualRevisionSha256',input_props->>'expectedSourceCommit'
                  from remotion_render where input_props->>'packageId'=:package
                  order by created_at,id limit 4041
                """).param("package",scope.packageId().toString()).query((rs,n)->new HistoryRow(rs.getObject(1,UUID.class),rs.getString(2),rs.getString(3),rs.getString(4),rs.getLong(5),rs.getInt(6),rs.getString(7),rs.getString(8),rs.getString(9),rs.getString(10))).list();
        if(rows.size()>4040)throw blocked("RENDER_HISTORY_LIMIT");
        List<ScenePlanAdmissionHistory.Attempt> attempts=new ArrayList<>();
        for(var row:rows){
            if(!"SUCCEEDED".equals(row.status())||row.shot()==null||!row.shot().matches("SHOT(0[1-9]|[1-3][0-9]|40)")||row.request()==null||!commit.equals(row.commit()))
                throw blocked("RENDER_HISTORY_REQUIRES_OPERATOR_REVIEW");
            int index=Integer.parseInt(row.shot().substring(4));
            if(index>scope.locks().size()+1)throw blocked("FUTURE_RENDER_HISTORY");
            var props=ScenePlanAdmissionReceiptStore.requireRecorded(jdbc,mapper,scope.packageId(),row.shot(),row.id());
            if(shot.equals(row.shot())){
                var v=pc.preview().voice();
                var media=new Media(scope.packageId(),scope.episodeKey(),scope.sourceSha256(),shot,row.id(),row.key(),row.sha(),row.bytes(),row.frames(),row.commit(),v.takeId(),v.revision(),v.narrationSha256(),v.audioSha256(),v.alignmentMetadataSha256());
                if(pc.context().predecessor()!=null)requirePrefixProps(props,context.prefix());
                verifyRender(scope,media,pc,props);
                ScenePlanDirectorReviewService.verifyBytes(objects,media);
            }else{
                // The locked winner was already verified byte-for-byte above. Verify any superseded
                // successful attempts too, with their own admission and native receipt, not the winner's hash.
                var locked=context.prefix().get(index-1);
                if(!row.id().equals(locked.predecessor().renderId())){
                    var media=ScenePlanDirectorReviewService.readMedia(jdbc,scope,row.shot(),row.id(),false);
                    var winner=locked.review().media();
                    if(!media.voiceTakeId().equals(winner.voiceTakeId())||media.scriptRevision()!=winner.scriptRevision()
                            ||!media.narrationSha256().equals(winner.narrationSha256())||!media.audioSha256().equals(winner.audioSha256())
                            ||!media.alignmentSha256().equals(winner.alignmentSha256()))throw blocked("HISTORICAL_VOICE_DRIFT");
                    if(row.revision()!=null&&ledger.history(scope.packageId(),row.shot()).stream().noneMatch(d->row.revision().equals(d.revisionSha256())))
                        throw blocked("HISTORICAL_REVISION_MISSING");
                    try{
                        if(index==1){
                            if(!"ADMITTED_SCENE_PLAN_V1".equals(text(props,"scope")))throw blocked("HISTORICAL_WIRE_SCOPE");
                            Plan p=strictReader(Plan.class).readValue(text(props,"scenePlanJson"));
                            ScenePlanExecutionContract.verifyPlan(p);
                        }else{
                            requirePrefixProps(props,context.prefix().subList(0,index-1));
                            ContinuedPlan w=strictReader(ContinuedPlan.class).readValue(text(props,"scenePlanJson"));
                            ScenePlanExecutionContract.verifyContinuedPlan(w);
                            if(!context.prefix().get(index-2).predecessor().equals(w.predecessor()))throw blocked("HISTORICAL_PREDECESSOR_DRIFT");
                        }
                    }catch(java.io.IOException invalid){throw blocked("HISTORICAL_WIRE_INVALID");}
                    ScenePlanWorkerReceiptStore.requireRecorded(jdbc,mapper,media);
                    ScenePlanDirectorReviewService.verifyBytes(objects,media);
                }
            }
            attempts.add(new ScenePlanAdmissionHistory.Attempt(row.shot(),row.id(),UUID.fromString(row.request()),row.status(),row.revision(),row.sha(),true));
        }
        ScenePlanAdmissionHistory.requireNext(scope,shot,request,latest,attempts);
        if(latest!=null){
            var parent=rows.stream().filter(r->r.id().equals(latest.parentRenderId())).findFirst().orElseThrow();
            if(!("mediaos/media/video/v1/"+parent.id()+".mp4").equals(parent.key()))throw blocked("REVISION_PARENT_OBJECT_KEY");
            // Actual predecessor render bytes, not a HEAD assertion.
            try{
                var digest=java.security.MessageDigest.getInstance("SHA-256");
                try(var out=new java.security.DigestOutputStream(java.io.OutputStream.nullOutputStream(),digest)){
                    objects.streamVideoRange(parent.key(),parent.sha(),parent.bytes(),0,parent.bytes()-1,out);
                }
                if(!java.util.HexFormat.of().formatHex(digest.digest()).equals(parent.sha()))throw blocked("REVISION_PARENT_BYTE_DRIFT");
            }catch(java.io.IOException|java.security.NoSuchAlgorithmException ex){throw blocked("REVISION_PARENT_BYTE_READBACK_FAILED");}
        }
    }
    private record HistoryRow(UUID id,String status,String key,String sha,long bytes,int frames,String shot,String request,String revision,String commit){}
    static List<String> hashes(JsonNode array){
        if(!array.isArray()||array.size()!=3)throw blocked("EXACT_THREE_PROTOTYPE_HASHES_REQUIRED");
        List<String> list=new ArrayList<>();array.forEach(n->{if(!n.isTextual()||!sha(n.textValue()))throw blocked("INVALID_PROTOTYPE_HASH");list.add(n.textValue());});
        if(new HashSet<>(list).size()!=3)throw blocked("DUPLICATE_PROTOTYPE_HASH");return List.copyOf(list);
    }
    static String text(JsonNode n,String key){String x=n.path(key).textValue();if(x==null)throw blocked("MISSING_ADMISSION_FIELD_"+key);return x;}
    static String nullable(JsonNode n,String key){var v=n.path(key);if(v.isMissingNode()||v.isNull())return null;if(!v.isTextual())throw blocked("INVALID_ADMISSION_FIELD_"+key);return v.textValue();}
    static IllegalStateException blocked(String reason){return new IllegalStateException(reason);}
}
