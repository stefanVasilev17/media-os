package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.io.IOException;

/** First real SHOT path; uses existing queue and private media storage, disabled until native release verification. */
@Service
public class ScenePlanExecutionService {
    private static final UUID PROJECT=UUID.fromString("11111111-1111-1111-1111-111111111111");
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final EpisodePackageImportService packages;
    private final EpisodePackageSceneAdmissionService admission;
    private final MediaObjectStore objects;
    private final boolean enabled;
    private final String commit,verifiedCommit;

    public ScenePlanExecutionService(JdbcClient jdbc,ObjectMapper mapper,EpisodePackageImportService packages,
            EpisodePackageSceneAdmissionService admission,MediaObjectStore objects,
            @Value("${mediaos.scene-plan.execution-enabled:false}") boolean enabled,
            @Value("${RAILWAY_GIT_COMMIT_SHA:}") String commit,
            @Value("${mediaos.scene-plan.native-verified-commit:}") String verifiedCommit){
        this.jdbc=jdbc;this.mapper=mapper;this.packages=packages;this.admission=admission;this.objects=objects;
        this.enabled=enabled;this.commit=commit;this.verifiedCommit=verifiedCommit;
    }

    private ScenePlanDirectorReviewService reviewService;
    private ScenePlanProductionProofVerifier proofVerifier;
    private ScenePlanVisualRevisionLedger revisionLedger;
    @org.springframework.beans.factory.annotation.Autowired(required=false)
    void wireRevisionAdmission(ScenePlanDirectorReviewService reviewService,ScenePlanProductionProofVerifier proofVerifier,ScenePlanVisualRevisionLedger ledger){
        this.reviewService=reviewService;this.proofVerifier=proofVerifier;this.revisionLedger=ledger;
    }
    /** A later-SHOT preview is not a render admission, even if execution is enabled. */
    public ScenePlanProductionProofVerifier.NextPreview nextPreview(UUID packageId,String shot){
        DirectorIdentity.requireDirector();
        if(reviewService==null||proofVerifier==null||packageId==null||shot==null||!shot.matches("SHOT(0[1-9]|[1-3][0-9]|40)"))
            throw conflict("SCENE_PLAN_PREVIEW_NOT_AVAILABLE");
        try{return reviewService.nextPreview(packageId,shot);}
        catch(IllegalArgumentException|IllegalStateException failure){
            String reason=failure.getMessage();
            throw conflict(reason!=null&&reason.matches("[A-Z0-9_]{3,100}")?reason:"SCENE_PLAN_PREVIEW_BLOCKED");
        }
    }
    public record RevisionSelection(String expectedRevisionSha256,List<String> candidatePrototypeSha256s,String selectedPrototypeSha256) {}
    public record RevisionPreview(String revisionSha256,String previewSha256,DeterministicScenePlanner.Plan plan) {}
    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.SERIALIZABLE)
    public RevisionPreview previewRevision(UUID packageId,RevisionSelection selection){
        requireRevisionEnabled();
        var scope=reviewService.scope(packageId);var pc=proofVerifier.current(scope,"SHOT01");
        var latest=revisionLedger.latest(packageId,"SHOT01");
        var proto=revisionPrototype(selection,latest);
        var next=ScenePlanVisualRevision.compileNext(scope,pc.context(),latest,proto);
        return new RevisionPreview(latest.revisionSha256(),ScenePlanProductionProofVerifier.revisionPreview(pc,next,selection.candidatePrototypeSha256s()),next.plan());
    }
    private void requireRevisionEnabled(){
        if(reviewService==null||proofVerifier==null||revisionLedger==null||!enabled)throw conflict("REVISION_EXECUTION_NOT_ENABLED");
        proofVerifier.requireRelease();
    }
    private static ScenePlanVisualRevision.PrototypeReceipt revisionPrototype(RevisionSelection selection,ScenePlanVisualRevision.Draft latest){
        if(selection==null||latest==null||!latest.revisionSha256().equals(selection.expectedRevisionSha256())||selection.candidatePrototypeSha256s()==null)
            throw conflict("CURRENT_REVISION_SELECTION_REQUIRED");
        return new ScenePlanVisualRevision.PrototypeReceipt(latest.revisionSha256(),new SceneSpecIntake.PrototypeSelection(selection.candidatePrototypeSha256s(),selection.selectedPrototypeSha256()));
    }
    public record Receipt(UUID renderId,String status,String previewSha256,String scenePlanSha256,int frames) {}
    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.SERIALIZABLE)
    public Receipt queue(UUID packageId,ScenePlanExecutionContract.Request request,List<MultipartFile> files,UUID auditId){
        return queueInternal(packageId,request,files,auditId,null);
    }
    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.SERIALIZABLE)
    public Receipt queueRevision(UUID packageId,ScenePlanExecutionContract.Request request,List<MultipartFile> files,UUID auditId,RevisionSelection selection){
        requireRevisionEnabled();if(selection==null)throw conflict("CURRENT_REVISION_SELECTION_REQUIRED");
        return queueInternal(packageId,request,files,auditId,selection);
    }
    private Receipt queueInternal(UUID packageId,ScenePlanExecutionContract.Request request,List<MultipartFile> files,UUID auditId,RevisionSelection revision){
        var actor=DirectorIdentity.requireDirector();
        if(!enabled||commit==null||!commit.matches("[a-f0-9]{40}")||!commit.equals(verifiedCommit))throw conflict("NATIVE_RELEASE_NOT_ENABLED");
        if(auditId==null||request==null||request.requestId()==null||!Boolean.TRUE.equals(request.confirmCpuRender())||!Boolean.TRUE.equals(request.confirmPrototypeSelection()))throw conflict("AUDITED_DIRECTOR_CONSENT_REQUIRED");
        if(files==null||files.size()!=3||files.stream().anyMatch(f->f==null||f.getSize()<24||f.getSize()>ScenePlanExecutionContract.MAX_PROTOTYPE_BYTES))throw conflict("EXACT_THREE_BOUNDED_PNGS_REQUIRED");
        // Serialize this new package mutation against other admission attempts. Existing owners are rechecked below.
        jdbc.sql("select id from episode_package_import where id=:id and director_issuer=:issuer and director_subject=:subject for update")
                .param("id",packageId).param("issuer",actor.issuer()).param("subject",actor.subject())
                .query(UUID.class).optional().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Director-owned package not found."));
        ScenePlanAdmissionReceiptStore.requireCurrentAudit(jdbc,auditId,packageId,"SHOT01","render");
        var source=packages.get(packageId);
        if(!SceneProductionPreflight.eligible(source.episodeKey()))throw conflict("PROTECTED_OR_SYNTHETIC_EPISODE");
        EpisodePackageScenePlanningService.Preview preview;
        ScenePlanVisualRevision.PrototypeReceipt verifiedPrototype=null;
        ScenePlanVisualRevision.Draft latest=null;
        DeterministicScenePlanner.Plan plan;
        String previewSha;
        List<String> candidates;
        String selected;
        try{
            List<byte[]> actual=new ArrayList<>();for(var f:files)actual.add(f.getBytes());
            if(revision==null){
                var checked=admission.inspect(packageId);preview=checked.planPreview();
                if(!"PLAN_REVIEW_ONLY".equals(checked.selection().status())||preview==null||preview.voice()==null
                        ||!"PLAN_PREVIEW_ONLY".equals(preview.result().status())||preview.result().plan()==null
                        ||!packageId.equals(preview.packageId())||!source.sourceSha256().equals(preview.sourceSha256())
                        ||!source.episodeKey().equals(preview.episodeKey())||!"SHOT01".equals(preview.shotKey())
                        ||!ScenePlanExecutionContract.REFERENCE.equals(preview.referenceCommit()))throw conflict("EXACT_SERVER_PLAN_NOT_READY");
                var shot=source.shots().stream().filter(x->"SHOT01".equals(x.shotKey())).findFirst().orElseThrow();
                var selection=shot.visualStory().path("sceneSpec").path("prototypeSelection");
                var expected=ScenePlanProductionProofVerifier.hashes(selection.path("candidateSha256s"));
                selected=selection.path("selectedSha256").textValue();
                candidates=ScenePlanExecutionContract.verifyPrototypes(actual,expected,selected,request.selectedPrototypeSha256());
                plan=preview.result().plan();previewSha=preview.result().previewSha256();
            }else{
                var scope=reviewService.scope(packageId);var pc=proofVerifier.current(scope,"SHOT01");preview=pc.preview();
                latest=revisionLedger.latest(packageId,"SHOT01");var supplied=revisionPrototype(revision,latest);
                selected=revision.selectedPrototypeSha256();
                candidates=ScenePlanExecutionContract.verifyPrototypes(actual,revision.candidatePrototypeSha256s(),selected,request.selectedPrototypeSha256());
                verifiedPrototype=new ScenePlanVisualRevision.PrototypeReceipt(supplied.bindingSha256(),new SceneSpecIntake.PrototypeSelection(candidates,selected));
                var next=ScenePlanVisualRevision.compileNext(scope,pc.context(),latest,verifiedPrototype);plan=next.plan();
                previewSha=ScenePlanProductionProofVerifier.revisionPreview(pc,next,candidates);
            }
            ScenePlanExecutionContract.verifyConsent(request,source.episodeKey(),previewSha,commit,verifiedCommit,enabled,plan.durationInFrames());
            ScenePlanExecutionContract.verifyPlan(plan);
        }catch(IOException|IllegalArgumentException ex){throw conflict(ex.getMessage());}
        var voice=preview.voice();
        var identity=new ScenePlanVoiceAccess.Identity(packageId,source.episodeKey(),source.sourceSha256(),voice.takeId(),voice.revision(),
                voice.narrationSha256(),voice.audioSha256(),voice.audioBytes(),voice.alignmentMetadataSha256(),plan.durationInFrames());
        var audio=ScenePlanVoiceAccess.requireCurrent(jdbc,identity);
        objects.requireWritable();
        objects.downloadVerified(audio.objectKey(),audio.sha256(),audio.bytes()); // actual bytes, not only a DB receipt
        // Shared CPU claim path takes this same transaction-scoped lock. The queue-table locks also serialize new insertions.
        if(!ScenePlanCpuLane.tryLock(jdbc))throw conflict("SHARED_CPU_LANE_BUSY");
        jdbc.sql("set local lock_timeout='3s'").update();
        jdbc.sql("lock table remotion_render, episode_director_film_job, episode_reel, episode_reel_vertical in share row exclusive mode").update();
        boolean busy=jdbc.sql("""
                select exists(select 1 from remotion_render where status in ('QUEUED','RUNNING'))
                    or exists(select 1 from episode_director_film_job where status in ('QUEUED','RUNNING'))
                    or exists(select 1 from episode_reel where state in ('QUEUED','RUNNING'))
                    or exists(select 1 from episode_reel_vertical where state in ('QUEUED','RUNNING'))
                    or exists(select 1 from remotion_render where input_props->>'renderRequestId'=:request
                          or (:initial=true and input_props->>'packageId'=:package)
                          or exists(select 1 from episode_factory_production_run run where run.package_id=:id and run.id::text=remotion_render.input_props->>'runId'))
                """).param("request",request.requestId().toString()).param("package",packageId.toString()).param("id",packageId).param("initial",revision==null).query(Boolean.class).single();
        if(busy)throw conflict("ACTIVE_WORK_OR_EXISTING_RENDER_HISTORY");
        boolean capable=jdbc.sql("""
                select exists(select 1 from episode_factory_worker_capability where source_commit=:sha and build_checked=true
                    and bundled_scenes @> '["AT-SCENE-PLAN-V1"]'::jsonb and last_heartbeat_at>now()-interval '120 seconds')
                """).param("sha",commit).query(Boolean.class).single();
        if(!capable)throw conflict("MATCHING_FACTORY_SCENE_PLAN_BUNDLE_NOT_REPORTED");
        ScenePlanVoiceAccess.freezeCurrentIdentity(jdbc);
        ScenePlanVoiceAccess.requireCurrent(jdbc,identity); // reject drift after the storage read and locks
        if(revision!=null){
            var rechecked=reviewService.prepareNextPlanInAdmissionTransaction(packageId,request.requestId(),verifiedPrototype);
            if(!"SHOT01".equals(rechecked.shotKey())||!latest.revisionSha256().equals(rechecked.revisionSha256())||!plan.equals(rechecked.plan()))throw conflict("REVISION_ADMISSION_DRIFT");
        }else if(jdbc.sql("select exists(select 1 from episode_package_scene_revision where package_id=:package and shot_key='SHOT01')")
                .param("package",packageId).query(Boolean.class).single())throw conflict("INITIAL_RENDER_HAS_REVISION_HISTORY");
        String planJson;
        try{planJson=mapper.writeValueAsString(plan);}catch(Exception ex){throw conflict("PLAN_ENCODING_FAILED");}
        if(planJson.getBytes(StandardCharsets.UTF_8).length>64000)throw conflict("PLAN_WIRE_SIZE");
        String planSha=ScenePlanExecutionContract.digest(planJson.getBytes(StandardCharsets.UTF_8));
        Map<String,Object> props=new LinkedHashMap<>();
        props.put("scope","ADMITTED_SCENE_PLAN_V1");props.put("packageId",packageId.toString());props.put("episodeKey",source.episodeKey());props.put("shotKey","SHOT01");
        props.put("sourceSha256",source.sourceSha256());props.put("expectedSourceCommit",commit);props.put("referenceCommit",preview.referenceCommit());
        props.put("referenceDependencySha256",preview.referenceDependencySha256());props.put("catalogSha256",preview.catalogSha256());
        props.put("previewSha256",previewSha);if(latest!=null)props.put("visualRevisionSha256",latest.revisionSha256());props.put("scenePlanSha256",planSha);props.put("scenePlanJson",planJson);
        props.put("durationInFrames",plan.durationInFrames());props.put("maximumFrames",request.maximumFrames());props.put("voiceTakeId",voice.takeId().toString());
        props.put("measuredSeconds",voice.measuredSeconds().toPlainString());props.put("scriptRevision",voice.revision());props.put("narrationSha256",voice.narrationSha256());props.put("audioSha256",voice.audioSha256());
        props.put("audioBytes",voice.audioBytes());props.put("alignmentMetadataSha256",voice.alignmentMetadataSha256());
        props.put("candidatePrototypeSha256s",candidates);props.put("selectedPrototypeSha256",selected);props.put("prototypeBytesVerified",true);
        props.put("directorCpuApproved",true);props.put("previewOnly",false);props.put("renderRequestId",request.requestId().toString());props.put("auditId",auditId.toString());
        String json;try{json=mapper.writeValueAsString(props);}catch(Exception ex){throw conflict("RENDER_INPUT_ENCODING_FAILED");}
        String hash=EpisodePackageValidator.sha256("mediaos.scene-plan-execution.v1|"+packageId+"|"+commit+"|"+previewSha+"|"+planSha);
        UUID render=UUID.randomUUID();
        jdbc.sql("""
                insert into remotion_render(id,project_id,episode_id,composition_id,render_key,engine_version,input_props,render_hash,
                    profile,status,width,height,fps,duration_in_frames,progress)
                values(:id,:project,null,:composition,:composition,:engine,cast(:props as jsonb),:hash,'REVIEW','QUEUED',1920,1080,30,:frames,0)
                """).param("id",render).param("project",PROJECT).param("composition",ScenePlanExecutionContract.COMPOSITION)
                .param("engine","AT_SCENE_PLAN_"+commit.substring(0,12)).param("props",json).param("hash",hash).param("frames",plan.durationInFrames()).update();
        ScenePlanAdmissionReceiptStore.record(jdbc,render,packageId,"SHOT01",request.requestId(),auditId,actor.issuer(),actor.subject(),json);
        return new Receipt(render,"QUEUED",previewSha,planSha,plan.durationInFrames());
    }
    /** Exact release gates are evaluated before V140-dependent code. No auto-enqueue from LOCK. */
    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.SERIALIZABLE)
    public RevisionPreview previewRevision(UUID packageId,String shot,RevisionSelection selection){
        requireLaterShot(shot);requireRevisionEnabled();proofVerifier.requireContinuityRelease();
        var scope=reviewService.scope(packageId);var pc=proofVerifier.current(scope,shot);
        var latest=revisionLedger.latest(packageId,shot);
        var proto=revisionPrototype(selection,latest);
        var next=ScenePlanVisualRevision.compileNext(scope,pc.context(),latest,proto);
        return new RevisionPreview(latest.revisionSha256(),ScenePlanProductionProofVerifier.revisionPreview(pc,next,selection.candidatePrototypeSha256s()),next.plan());
    }
    private static void requireLaterShot(String shot){
        if(shot==null||!shot.matches("SHOT(0[2-9]|[1-3][0-9]|40)"))throw conflict("INVALID_CONTINUED_SHOT");
    }
    /** Write the actual V2 queue and immutable admission receipt atomically. This does not
     * grant release approval: the exact continuation verification commit is default-empty. */
    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.SERIALIZABLE)
    public Receipt queueContinued(UUID packageId,String shot,ScenePlanExecutionContract.Request request,
                                  List<MultipartFile> files,UUID auditId,RevisionSelection revision){
        var actor=DirectorIdentity.requireDirector();requireLaterShot(shot);
        requireRevisionEnabled();proofVerifier.requireContinuityRelease();
        if(packageId==null||auditId==null||request==null||request.requestId()==null
                ||!Boolean.TRUE.equals(request.confirmCpuRender())||!Boolean.TRUE.equals(request.confirmPrototypeSelection()))
            throw conflict("AUDITED_DIRECTOR_CONSENT_REQUIRED");
        if(files==null||files.size()!=3||files.stream().anyMatch(f->f==null||f.getSize()<24||f.getSize()>ScenePlanExecutionContract.MAX_PROTOTYPE_BYTES))
            throw conflict("EXACT_THREE_BOUNDED_PNGS_REQUIRED");
        // Lock queue/voice relations before the first SELECT obtains the serializable snapshot.
        // A busy advisory lane is never waited on: rollback releases relation locks immediately.
        jdbc.sql("set local lock_timeout='3s'").update();
        jdbc.sql("lock table remotion_render, episode_director_film_job, episode_reel, episode_reel_vertical in share row exclusive mode").update();
        ScenePlanVoiceAccess.freezeCurrentIdentity(jdbc);
        if(!ScenePlanCpuLane.tryLock(jdbc))throw conflict("SHARED_CPU_LANE_BUSY");
        var scope=reviewService.scope(packageId); // owner-checked row lock, all queue lanes and legacy state
        ScenePlanAdmissionReceiptStore.requireCurrentAudit(jdbc,auditId,packageId,shot,"render");
        var context=proofVerifier.currentWriteContext(scope,shot);
        var pc=context.planning();var preview=pc.preview();var voice=preview.voice();
        var latest=revisionLedger.latest(packageId,shot);
        if((latest==null)!=(revision==null))throw conflict("CURRENT_REVISION_SELECTION_REQUIRED");
        if(!ScenePlanExecutionContract.REFERENCE.equals(preview.referenceCommit()))throw conflict("EXACT_SERVER_PLAN_NOT_READY");
        try{
            List<byte[]> actual=new ArrayList<>();for(var f:files)actual.add(f.getBytes());
            String selected=revision==null?pc.context().spec().selectedPrototypeSha256():revision.selectedPrototypeSha256();
            List<String> expected=revision==null?pc.originalPrototypeHashes():revision.candidatePrototypeSha256s();
            if(revision!=null)revisionPrototype(revision,latest);
            List<String> candidates=ScenePlanExecutionContract.verifyPrototypes(actual,expected,selected,request.selectedPrototypeSha256());
            var prototype=new ScenePlanVisualRevision.PrototypeReceipt(latest==null?preview.result().plan().fingerprint():latest.revisionSha256(),
                    new SceneSpecIntake.PrototypeSelection(candidates,selected));
            // Validates all historical receipts and the latest draft inside THIS admission transaction.
            var next=reviewService.prepareNextPlanInAdmissionTransaction(packageId,request.requestId(),prototype);
            var wire=next.continuedWire();
            if(wire==null||!wire.predecessor().equals(pc.context().predecessor())||!shot.equals(next.shotKey())
                    ||!ScenePlanDirectorReviewPolicy.chainSha256(scope).equals(next.chainSha256())
                    ||!Objects.equals(latest==null?null:latest.revisionSha256(),next.revisionSha256()))throw conflict("CONTINUED_ADMISSION_DRIFT");
            ScenePlanExecutionContract.verifyContinuedPlan(wire);
            String previewSha=latest==null?preview.result().previewSha256():ScenePlanProductionProofVerifier.revisionPreview(pc,next,candidates);
            if(latest==null&&!preview.result().plan().equals(wire.plan()))throw conflict("CONTINUED_PREVIEW_DRIFT");
            var plan=wire.plan();
            ScenePlanExecutionContract.verifyConsent(request,scope.episodeKey(),previewSha,commit,verifiedCommit,enabled,plan.durationInFrames());
            var identity=new ScenePlanVoiceAccess.Identity(packageId,scope.episodeKey(),scope.sourceSha256(),voice.takeId(),voice.revision(),
                    voice.narrationSha256(),voice.audioSha256(),voice.audioBytes(),voice.alignmentMetadataSha256(),plan.durationInFrames());
            var audio=ScenePlanVoiceAccess.requireNextPreview(jdbc,identity,scope,shot,voice.measuredSeconds());
            objects.requireWritable();objects.downloadVerified(audio.objectKey(),audio.sha256(),audio.bytes());
            boolean duplicate=jdbc.sql("""
                    select exists(select 1 from remotion_render where input_props->>'renderRequestId'=:request)
                      or exists(select 1 from episode_scene_plan_admission_receipt where request_id=:uuid or audit_id=:audit)
                    """).param("request",request.requestId().toString()).param("uuid",request.requestId()).param("audit",auditId).query(Boolean.class).single();
            if(duplicate)throw conflict("DUPLICATE_RENDER_REQUEST_OR_AUDIT");
            boolean capable=jdbc.sql("""
                    select exists(select 1 from episode_factory_worker_capability where source_commit=:sha and build_checked=true
                      and bundled_scenes @> '["AT-SCENE-PLAN-V1"]'::jsonb and last_heartbeat_at>now()-interval '120 seconds')
                    """).param("sha",commit).query(Boolean.class).single();
            if(!capable)throw conflict("MATCHING_FACTORY_SCENE_PLAN_BUNDLE_NOT_REPORTED");
            // Recheck identity, scope and exact wire before committing the new row. No paid voice generation.
            if(!scope.equals(reviewService.scope(packageId)))throw conflict("CONTINUED_SCOPE_DRIFT");
            ScenePlanVoiceAccess.requireNextPreview(jdbc,identity,scope,shot,voice.measuredSeconds());
            String wireJson=mapper.writeValueAsString(wire);
            if(wireJson.getBytes(StandardCharsets.UTF_8).length>64000)throw conflict("PLAN_WIRE_SIZE");
            String wireSha=ScenePlanExecutionContract.digest(wireJson.getBytes(StandardCharsets.UTF_8));
            Map<String,Object> props=new LinkedHashMap<>();
            props.put("scope",DeterministicScenePlanner.CONTINUITY_SCOPE);props.put("packageId",packageId.toString());
            props.put("episodeKey",scope.episodeKey());props.put("shotKey",shot);props.put("sourceSha256",scope.sourceSha256());
            props.put("expectedSourceCommit",commit);props.put("referenceCommit",preview.referenceCommit());
            props.put("referenceDependencySha256",preview.referenceDependencySha256());props.put("catalogSha256",preview.catalogSha256());
            props.put("previewSha256",previewSha);props.put("scenePlanSha256",wireSha);props.put("scenePlanJson",wireJson);
            props.put("predecessorLocks",ScenePlanProductionProofVerifier.prefixProof(context.prefix()));
            if(latest!=null)props.put("visualRevisionSha256",latest.revisionSha256());
            props.put("durationInFrames",plan.durationInFrames());props.put("maximumFrames",request.maximumFrames());
            props.put("voiceTakeId",voice.takeId().toString());props.put("measuredSeconds",voice.measuredSeconds().toPlainString());
            props.put("scriptRevision",voice.revision());props.put("narrationSha256",voice.narrationSha256());props.put("audioSha256",voice.audioSha256());
            props.put("audioBytes",voice.audioBytes());props.put("alignmentMetadataSha256",voice.alignmentMetadataSha256());
            props.put("candidatePrototypeSha256s",candidates);props.put("selectedPrototypeSha256",selected);props.put("prototypeBytesVerified",true);
            props.put("directorCpuApproved",true);props.put("previewOnly",false);props.put("renderRequestId",request.requestId().toString());props.put("auditId",auditId.toString());
            String json=mapper.writeValueAsString(props);
            if(json.getBytes(StandardCharsets.UTF_8).length>131072)throw conflict("ADMISSION_WIRE_SIZE");
            String hash=EpisodePackageValidator.sha256("mediaos.scene-plan-execution.v2|"+packageId+"|"+shot+"|"+commit+"|"+previewSha+"|"+wireSha);
            UUID render=UUID.randomUUID();
            int inserted=jdbc.sql("""
                    insert into remotion_render(id,project_id,episode_id,composition_id,render_key,engine_version,input_props,render_hash,
                        profile,status,width,height,fps,duration_in_frames,progress)
                    values(:id,:project,null,:composition,:composition,:engine,cast(:props as jsonb),:hash,'REVIEW','QUEUED',1920,1080,30,:frames,0)
                    """).param("id",render).param("project",PROJECT).param("composition",ScenePlanExecutionContract.COMPOSITION)
                    .param("engine","AT_SCENE_PLAN_"+commit.substring(0,12)).param("props",json).param("hash",hash).param("frames",plan.durationInFrames()).update();
            if(inserted!=1)throw conflict("RENDER_QUEUE_INSERT_FAILED");
            ScenePlanAdmissionReceiptStore.record(jdbc,render,packageId,shot,request.requestId(),auditId,actor.issuer(),actor.subject(),json);
            return new Receipt(render,"QUEUED",previewSha,wireSha,plan.durationInFrames());
        }catch(IOException|IllegalArgumentException|IllegalStateException ex){
            String reason=ex.getMessage();throw conflict(reason!=null&&reason.matches("[A-Z0-9_]{3,100}")?reason:"CONTINUED_ADMISSION_BLOCKED");
        }
    }
    private static ResponseStatusException conflict(String reason){return new ResponseStatusException(HttpStatus.CONFLICT,reason);}
}
