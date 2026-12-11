package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.core.JsonParser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.*;
import static com.architecturalthinking.mediaos.workflow.ScenePlanDirectorReviewPolicy.*;

/** Option B source candidate. Reuses the existing job and MP4 compatibility row.
 * A separate proposed append-only receipt table binds a typed canonical MOV + playback MP4.
 * No schema migration, automatic enablement, legacy worker claim, or old AAC receipt upgrade.
 */
@Service
class ScenePlanFilmExecutionService {
    private static final Logger LOG=LoggerFactory.getLogger(ScenePlanFilmExecutionService.class);
    static final String PREFIX="SCENE_PLAN_OPTION_B_V1:";
    static final String READY_PREFIX="SCENE_PLAN_OPTION_B_READY_V1:";
    private static final String KEY_PREFIX="mediaos/media/video/v1/";
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final MediaObjectStore store;
    private final ObjectProvider<ScenePlanProductionProofVerifier> proofs;
    private final TransactionTemplate tx;
    private final boolean configured;
    private final String commit,nativeCommit,continuityCommit,assemblyCommit,optionBCommit,expectedNativeIdentity;
    private final OptionBReceiptRepository receipts;
    private final OptionBTypedObjectStore typedStorage;

    ScenePlanFilmExecutionService(JdbcClient jdbc,ObjectMapper mapper,MediaObjectStore store,
            ObjectProvider<ScenePlanProductionProofVerifier> proofs,PlatformTransactionManager manager,
            @Value("${mediaos.scene-plan.assembly-enabled:false}") boolean assemblyEnabled,
            @Value("${mediaos.scene-plan.review-enabled:false}") boolean reviewEnabled,
            @Value("${mediaos.scene-plan.execution-enabled:false}") boolean executionEnabled,
            @Value("${RAILWAY_GIT_COMMIT_SHA:}") String commit,
            @Value("${mediaos.scene-plan.native-verified-commit:}") String nativeCommit,
            @Value("${mediaos.scene-plan.continuity-verified-commit:}") String continuityCommit,
            @Value("${mediaos.scene-plan.assembly-verified-commit:}") String assemblyCommit,
            @Value("${mediaos.scene-plan.option-b-enabled:false}") boolean optionBEnabled,
            @Value("${mediaos.scene-plan.option-b-verified-commit:}") String optionBCommit,
            @Value("${mediaos.scene-plan.option-b-native-identity:}") String expectedNativeIdentity) {
        this.jdbc=jdbc;this.mapper=mapper;this.store=store;this.proofs=proofs;
        this.configured=assemblyEnabled&&reviewEnabled&&executionEnabled&&optionBEnabled;
        this.optionBCommit=optionBCommit;this.expectedNativeIdentity=expectedNativeIdentity;
        this.receipts=new OptionBReceiptRepository(jdbc,mapper);this.typedStorage=store.optionBStorage();
        this.commit=commit;this.nativeCommit=nativeCommit;this.continuityCommit=continuityCommit;this.assemblyCommit=assemblyCommit;
        tx=new TransactionTemplate(manager);tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);
    }
    boolean enabled(){
        if(!configured||commit==null||!commit.matches("[a-f0-9]{40}")||!commit.equals(nativeCommit)||!commit.equals(continuityCommit)
                ||!commit.equals(assemblyCommit)||!commit.equals(optionBCommit)||!sha(expectedNativeIdentity)||proofs.getIfAvailable()==null)return false;
        try{return receipts.schemaReady();}catch(RuntimeException unavailable){return false;}
    }
    private void gate(){require(enabled(),"NATIVE_ASSEMBLY_RELEASE_NOT_VERIFIED");}
    record Request(UUID requestId,String expectedDependencySha256,Boolean confirmAssembly,Integer maximumFrames,Long maximumBytes) {}
    record LockedInput(Media media,String reviewSha256,String predecessorChainSha256,String planWireSha256,String workerReceiptSha256,String planFingerprint) {}
    record Admission(UUID packageId,String episodeKey,String sourceSha256,String directorIssuer,String directorSubject,
            UUID requestId,UUID auditId,String sourceCommit,String chainSha256,String dependencySha256,int maximumFrames,long maximumBytes,List<LockedInput> inputs) {}
    record Master(UUID filmId,String objectKey,String sha256,long bytes,int frames,int shots,String renderIds) {}
    record Completed(Admission admission,Master master,String pairReceiptSha256,String receiptSha256) {}
    record CanonicalView(String contract,String sha256,long bytes,int frames,int channels,String pcmSha256,String nativeReceiptSha256,String publicationReceiptSha256) {}
    private record Ready(Master playback,OptionBReceiptRepository.Stored<OptionBPublication.Pair> pair) {}
    record Status(String state,String dependencySha256,UUID requestId,Master master,boolean canExtractShorts,CanonicalView canonical) {}
    private record Job(UUID packageId,String raw,String state,int attempt,OffsetDateTime lease) {}
    private record Owner(String episode,String source,String original,String issuer,String subject,int count) {}
    private record LockReceipt(UUID audit,String review,String chain,String video) {}

    Status queue(UUID pkg,Request request,UUID audit,HttpServletRequest http){
        gate();var actor=DirectorIdentity.requireDirector();
        require(pkg!=null&&request!=null&&request.requestId()!=null&&audit!=null&&sha(request.expectedDependencySha256())
                &&Boolean.TRUE.equals(request.confirmAssembly())&&request.maximumFrames()!=null&&request.maximumBytes()!=null,
                "EXPLICIT_AUDITED_ASSEMBLY_REQUIRED");
        requireCurrentAudit(pkg,audit,"assemble",http);
        return tx.execute(status->{
            // Same lock order as generic render admission. No implicit retry or replacement.
            jdbc.sql("set local lock_timeout='3s'").update();
            jdbc.sql("lock table remotion_render, episode_director_film_job, episode_reel, episode_reel_vertical in share row exclusive mode").update();
            ScenePlanVoiceAccess.freezeCurrentIdentity(jdbc);
            require(ScenePlanCpuLane.tryLock(jdbc),"SHARED_CPU_LANE_BUSY");
            requireOwner(pkg,actor);Scope scope=ScenePlanDirectorReviewService.readScope(jdbc,pkg,true);
            require(progress(scope).complete()&&!scope.existingFilm()&&!scope.activeWork()&&!scope.legacyApproval(),"COMPLETE_IDLE_LOCK_CHAIN_REQUIRED");
            require(findJob(pkg)==null,"ASSEMBLY_ALREADY_ADMITTED_NO_IMPLICIT_RETRY");
            var proof=proofs.getObject();proof.requireContinuityRelease();
            var evidence=proof.verifiedLockedPrefix(scope);
            require(evidence.size()==scope.shotCount(),"COMPLETE_GENERIC_LOCK_RECEIPTS_REQUIRED");
            var inputs=new ArrayList<LockedInput>();
            for(int i=0;i<evidence.size();i++){
                var item=evidence.get(i);var review=item.review();var media=review.media();
                if(i>0)require("V2_STATE_MATCH_ONLY".equals(ScenePlanBoundaryContinuity.inspect(item.wire()).status()),"ASSEMBLY_BOUNDARY_STATE_DRIFT");
                var receipt=ScenePlanWorkerReceiptStore.requireRecorded(jdbc,mapper,media);
                inputs.add(new LockedInput(media,review.reviewSha256(),review.predecessorChainSha256(),
                        item.predecessor().planWireSha256(),receipt.receiptSha256(),review.planSha256()));
            }
            var lineage=lineage(scope,List.copyOf(inputs));
            require(lineage.dependencySha256().equals(request.expectedDependencySha256()),"ASSEMBLY_REVIEW_DEPENDENCY_CHANGED");
            require(request.maximumFrames()>=lineage.frames()&&request.maximumFrames()<=180000
                    &&request.maximumBytes()>=lineage.bytes()&&request.maximumBytes()<=MediaObjectStore.MAX_FILM_BYTES-8L*1024*1024,
                    "ASSEMBLY_BUDGET_NOT_APPROVED");
            store.requireWritable();requireAudit(pkg,audit,"assemble");
            Admission admission=new Admission(pkg,scope.episodeKey(),scope.sourceSha256(),actor.issuer(),actor.subject(),
                    request.requestId(),audit,commit,chainSha256(scope),lineage.dependencySha256(),request.maximumFrames(),request.maximumBytes(),List.copyOf(inputs));
            String raw=encode(admission);
            require(jdbc.sql("""
                insert into episode_director_film_job(package_id,render_ids,status,attempts)
                values(:pkg,:raw,'QUEUED',0) on conflict(package_id) do nothing
                """).param("pkg",pkg).param("raw",raw).update()==1,"ASSEMBLY_ALREADY_ADMITTED");
            return new Status("QUEUED",lineage.dependencySha256(),admission.requestId(),null,false,null);
        });
    }

    private static AssemblyLineage.Sequence lineage(Scope scope,List<LockedInput> inputs){
        var locks=new ArrayList<AssemblyLineage.LockedShot>();
        for(int i=0;i<inputs.size();i++){
            var m=inputs.get(i).media();
            locks.add(new AssemblyLineage.LockedShot(m.shotKey(),i+1,m.renderId(),m.objectKey(),m.videoSha256(),m.bytes(),m.frames(),
                    m.sourceCommit(),m.voiceTakeId(),m.scriptRevision(),m.narrationSha256(),m.audioSha256(),m.alignmentSha256(),true,true));
        }
        var view=AssemblyLineage.inspect(scope.packageId(),scope.episodeKey(),scope.sourceSha256(),scope.shotCount(),locks,null);
        require(view.sequence()!=null,"ASSEMBLY_LINEAGE_INVALID");return view.sequence();
    }
    private String encode(Admission a){
        try{String raw=PREFIX+mapper.writeValueAsString(a);require(raw.length()<=131072,"ASSEMBLY_RECEIPT_TOO_LARGE");return raw;}
        catch(IOException ex){throw new IllegalStateException("ASSEMBLY_RECEIPT_ENCODING_FAILED",ex);}
    }
    private Admission decode(String raw){
        require(raw!=null&&raw.startsWith(PREFIX)&&raw.length()<=131072,"ASSEMBLY_RECEIPT_INVALID");
        try{Admission a=mapper.readerFor(Admission.class).with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                .readValue(raw.substring(PREFIX.length()));
            require(a!=null&&a.inputs()!=null&&!a.inputs().isEmpty()&&a.inputs().size()<=40&&raw.equals(encode(a)),"ASSEMBLY_RECEIPT_NONCANONICAL");return a;
        }catch(IOException ex){throw new IllegalStateException("ASSEMBLY_RECEIPT_INVALID",ex);}
    }
    private String completed(Admission a,Master m,String pairReceipt){
        try{
            require(sha(pairReceipt),"OPTION_B_PAIR_RECEIPT_INVALID");
            String payload=mapper.writeValueAsString(List.of(a,m,pairReceipt));
            String digest=ScenePlanExecutionContract.digest(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            String raw=READY_PREFIX+mapper.writeValueAsString(new Completed(a,m,pairReceipt,digest));
            require(raw.length()<=131072,"MASTER_RECEIPT_TOO_LARGE");return raw;
        }catch(IOException ex){throw new IllegalStateException("MASTER_RECEIPT_ENCODING_FAILED",ex);}
    }
    private Completed decodeCompleted(String raw){
        require(raw!=null&&raw.startsWith(READY_PREFIX)&&raw.length()<=131072,"MASTER_RECEIPT_INVALID");
        try{
            Completed c=mapper.readerFor(Completed.class).with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                    .readValue(raw.substring(READY_PREFIX.length()));
            require(c!=null&&c.admission()!=null&&c.master()!=null&&raw.equals(completed(c.admission(),c.master(),c.pairReceiptSha256())),"MASTER_RECEIPT_NONCANONICAL");return c;
        }catch(IOException ex){throw new IllegalStateException("MASTER_RECEIPT_INVALID",ex);}
    }
    private Job findJob(UUID pkg){return jdbc.sql("select package_id,render_ids,status,attempts,lease_until from episode_director_film_job where package_id=:pkg")
            .param("pkg",pkg).query((r,n)->new Job(r.getObject(1,UUID.class),r.getString(2),r.getString(3),r.getInt(4),r.getObject(5,OffsetDateTime.class))).optional().orElse(null);}
    private Master film(UUID pkg){return jdbc.sql("select film_id,object_key,sha256,byte_count,duration_in_frames,shot_count,render_ids from episode_director_film where package_id=:pkg")
            .param("pkg",pkg).query((r,n)->new Master(r.getObject(1,UUID.class),r.getString(2),r.getString(3),r.getLong(4),r.getInt(5),r.getInt(6),r.getString(7))).optional().orElse(null);}

    /** Recheck server-owned admission against current rows, not a forged Director context.
     * Only the original HTTP admission invokes owner-authenticated verifiedLockedPrefix().
     * Worker and read paths independently reconstruct immutable V140 proof identities.
     */
    private AssemblyLineage.Sequence verify(Admission a,UUID pkg,boolean lock){
        gate();require(pkg.equals(a.packageId())&&commit.equals(a.sourceCommit())&&a.requestId()!=null&&a.auditId()!=null&&eligible(a.episodeKey()),"ASSEMBLY_ADMISSION_IDENTITY_DRIFT");
        Owner o=jdbc.sql("""
            select episode_key,source_sha256,original_source_text,director_issuer,director_subject,shot_count
            from episode_package_import where id=:pkg
            """+(lock?" for update":"")).param("pkg",pkg).query((r,n)->new Owner(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5),r.getInt(6))).optional().orElseThrow(()->blocked("ASSEMBLY_PACKAGE_MISSING"));
        require(o.episode().equals(a.episodeKey())&&o.source().equals(a.sourceSha256())&&o.source().equals(EpisodePackageValidator.sha256(o.original()))
                &&Objects.equals(o.issuer(),a.directorIssuer())&&Objects.equals(o.subject(),a.directorSubject())&&o.count()==a.inputs().size(),"ASSEMBLY_PACKAGE_DRIFT");
        requireAudit(pkg,a.auditId(),"assemble");
        require(!jdbc.sql("select exists(select 1 from episode_factory_production_run where package_id=:pkg)").param("pkg",pkg).query(Boolean.class).single(),"LEGACY_APPROVAL_CONFLICT");
        var locks=jdbc.sql("""
            select l.shot_key,l.render_id,r.video_sha256 from episode_director_shot_lock l join remotion_render r on r.id=l.render_id
            where l.package_id=:pkg order by l.shot_key
            """).param("pkg",pkg).query((r,n)->new Lock(r.getString(1),r.getObject(2,UUID.class),r.getString(3))).list();
        Scope scope=new Scope(pkg,o.episode(),o.source(),o.count(),List.copyOf(locks),false,false,false);
        require(progress(scope).complete()&&chainSha256(scope).equals(a.chainSha256()),"ASSEMBLY_LOCK_CHAIN_DRIFT");
        for(int i=0;i<locks.size();i++){
            var l=locks.get(i);var input=a.inputs().get(i);var m=input.media();
            require(l.shotKey().equals(m.shotKey())&&l.renderId().equals(m.renderId())&&l.videoSha256().equals(m.videoSha256())&&commit.equals(m.sourceCommit()),"ASSEMBLY_LOCK_IDENTITY_DRIFT");
            require(m.equals(ScenePlanDirectorReviewService.readMedia(jdbc,scope,l.shotKey(),l.renderId(),lock)),"ASSEMBLY_RENDER_VOICE_DRIFT");
            var receipt=jdbc.sql("""
                select c.audit_id,c.review_sha256,c.predecessor_chain_sha256,c.video_sha256
                from episode_scene_plan_lock_receipt c join remotion_render r on r.id=c.render_id
                where c.package_id=:pkg and c.shot_key=:shot and c.render_id=:render and c.director_issuer=:issuer and c.director_subject=:subject
                and r.video_retention_class='DIRECTOR_LOCKED' and r.video_expires_at is null and r.video_storage_verified_at is not null
                """).param("pkg",pkg).param("shot",l.shotKey()).param("render",l.renderId()).param("issuer",o.issuer()).param("subject",o.subject())
                    .query((r,n)->new LockReceipt(r.getObject(1,UUID.class),r.getString(2),r.getString(3),r.getString(4))).optional().orElseThrow(()->blocked("ASSEMBLY_LOCK_RECEIPT_MISSING"));
            ScenePlanAdmissionReceiptStore.requireAudit(jdbc,receipt.audit(),pkg,l.shotKey(),"lock");
            var props=ScenePlanAdmissionReceiptStore.requireRecorded(jdbc,mapper,pkg,l.shotKey(),l.renderId());
            var worker=ScenePlanWorkerReceiptStore.requireRecorded(jdbc,mapper,m);
            Scope before=new Scope(pkg,o.episode(),o.source(),o.count(),List.copyOf(locks.subList(0,i)),false,false,false);
            var review=review(before,m,new Proof(m,worker.planFingerprint(),worker.receiptSha256(),chainSha256(before)));
            require(receipt.review().equals(input.reviewSha256())&&receipt.review().equals(review.reviewSha256())
                    &&receipt.chain().equals(input.predecessorChainSha256())&&receipt.chain().equals(review.predecessorChainSha256())
                    &&receipt.video().equals(m.videoSha256())&&input.planWireSha256().equals(props.path("scenePlanSha256").textValue())
                    &&input.workerReceiptSha256().equals(worker.receiptSha256())&&input.planFingerprint().equals(worker.planFingerprint()),"ASSEMBLY_PROOF_DRIFT");
        }
        var sequence=lineage(scope,a.inputs());require(sequence.dependencySha256().equals(a.dependencySha256()),"ASSEMBLY_DEPENDENCY_DRIFT");
        require(a.maximumFrames()>=sequence.frames()&&a.maximumFrames()<=180000&&a.maximumBytes()>=sequence.bytes()
                &&a.maximumBytes()<=MediaObjectStore.MAX_FILM_BYTES-8L*1024*1024,"ASSEMBLY_APPROVED_BUDGET_DRIFT");return sequence;
    }

    private Job claim(){return tx.execute(status->{
        if(!enabled()||!ScenePlanCpuLane.tryLock(jdbc))return null;
        // Never requeue expired generic attempts. A stale worker cannot complete after expiry.
        jdbc.sql("""
            update episode_director_film_job set status='ERROR',error='Assembly lease expired; operator review required.',lease_until=null,updated_at=now()
            where status='RUNNING' and lease_until<=clock_timestamp() and left(render_ids,length(:prefix))=:prefix
            """).param("prefix",PREFIX).update();
        if(ScenePlanCpuLane.hasActiveScenePlan(jdbc)||ScenePlanCpuLane.hasRunningWork(jdbc))return null;
        return jdbc.sql("""
            with next_job as (
                select j.package_id from episode_director_film_job j join episode_package_import p on p.id=j.package_id
                where j.status='QUEUED' and j.attempts=0 and left(j.render_ids,length(:prefix))=:prefix
                  and p.episode_key ~ '^EP(00[89]|0[1-9][0-9]|[1-9][0-9]{2,7})$' and p.episode_key<>'EP900'
                order by j.created_at,j.package_id limit 1 for update of j skip locked
            ) update episode_director_film_job j set status='RUNNING',attempts=1,lease_until=clock_timestamp()+interval '120 minutes',updated_at=now()
              from next_job n where j.package_id=n.package_id
              returning j.package_id,j.render_ids,j.status,j.attempts,j.lease_until
            """).param("prefix",PREFIX).query((r,n)->new Job(r.getObject(1,UUID.class),r.getString(2),r.getString(3),r.getInt(4),r.getObject(5,OffsetDateTime.class))).optional().orElse(null);
    });}
    private void requireLease(Job j){require(j!=null&&j.attempt()==1&&j.lease()!=null&&jdbc.sql("""
            select exists(select 1 from episode_director_film_job where package_id=:pkg and render_ids=:raw and status='RUNNING'
              and attempts=:attempt and lease_until=:lease and lease_until>clock_timestamp())
            """).param("pkg",j.packageId()).param("raw",j.raw()).param("attempt",j.attempt()).param("lease",j.lease()).query(Boolean.class).single(),"ASSEMBLY_LEASE_LOST");}
    private static List<OptionBPublication.Source> sources(Admission a){return a.inputs().stream().map(x->{var m=x.media();return new OptionBPublication.Source(m.shotKey(),m.renderId(),m.objectKey(),m.videoSha256(),m.bytes(),m.frames());}).toList();}
    private void typedHead(OptionBPublication.Blob blob){try{typedStorage.head(blob);}catch(IOException ex){throw new IllegalStateException("OPTION_B_TYPED_STORAGE_DRIFT",ex);}}
    private void validatePair(Admission a,UUID id,String admissionRaw,OptionBPublication.Pair pair){
        require(pair.packageId().equals(a.packageId())&&pair.filmId().equals(id)&&pair.admissionSha256().equals(OptionBPublication.digest(admissionRaw))
                &&expectedNativeIdentity.equals(pair.canonical().nativeIdentity())&&a.inputs().stream().noneMatch(x->x.media().renderId().equals(id)),"OPTION_B_PUBLICATION_IDENTITY_DRIFT");
        OptionBPublication.validatePair(pair,sources(a),a.maximumFrames(),a.maximumBytes());
        typedHead(pair.canonical().blob());typedHead(pair.playback().blob());
    }
    private void lockMediaLane(){jdbc.sql("set local lock_timeout='3s'").update();jdbc.sql("lock table remotion_render, episode_director_film_job, episode_reel, episode_reel_vertical in share row exclusive mode").update();ScenePlanVoiceAccess.freezeCurrentIdentity(jdbc);}
    private void finish(Job job,Admission a,UUID filmId,OptionBPublication.Pair pair){
        tx.execute(status->{
            gate();lockMediaLane();var sequence=verify(a,job.packageId(),true);requireLease(job);
            validatePair(a,filmId,job.raw(),pair);var playback=pair.playback().blob();
            require(film(job.packageId())==null&&sequence.frames()==playback.frames(),"ASSEMBLY_OUTPUT_IDENTITY_DRIFT");
            require(jdbc.sql("""
                insert into episode_director_film(package_id,film_id,object_key,sha256,byte_count,shot_count,render_ids,duration_in_frames)
                values(:pkg,:id,:key,:sha,:bytes,:shots,:ids,:frames) on conflict(package_id) do nothing
                """).param("pkg",job.packageId()).param("id",filmId).param("key",playback.key()).param("sha",playback.sha256()).param("bytes",playback.bytes())
                    .param("shots",a.inputs().size()).param("ids",sequence.renderIds()).param("frames",sequence.frames()).update()==1,"MASTER_ALREADY_EXISTS");
            var stored=receipts.insertMaster(pair); // same transaction; append-only receipt, not a local file pointer
            Master master=new Master(filmId,playback.key(),playback.sha256(),playback.bytes(),sequence.frames(),a.inputs().size(),sequence.renderIds());
            String receipt=completed(a,master,stored.sha256());
            require(jdbc.sql("""
                update episode_director_film_job set status='READY',render_ids=:receipt,lease_until=null,error=null,updated_at=now()
                where package_id=:pkg and render_ids=:raw and status='RUNNING' and attempts=:attempt and lease_until=:lease and lease_until>clock_timestamp()
                """).param("pkg",job.packageId()).param("raw",job.raw()).param("receipt",receipt).param("attempt",job.attempt()).param("lease",job.lease()).update()==1,"ASSEMBLY_LEASE_LOST");
            return null;
        });
    }
    @Scheduled(initialDelayString="${MEDIAOS_FULL_FILM_START_DELAY_MS:15000}",fixedDelayString="${MEDIAOS_FULL_FILM_POLL_MS:4000}")
    public void process(){
        if(!enabled())return;
        Job job=null;Path scratch=null;UUID artifactId=null;
        try{
            job=claim();if(job==null)return;Admission a=decode(job.raw());final Job claimed=job;
            tx.execute(status->{requireLease(claimed);verify(a,claimed.packageId(),false);require(film(claimed.packageId())==null,"MASTER_ALREADY_EXISTS");return null;});
            store.requireWritable();scratch=Files.createTempDirectory("mediaos-option-b-film-").toAbsolutePath();artifactId=OptionBPublication.artifactIdentity(OptionBPublication.Kind.CANONICAL,a.packageId(),a.requestId(),OptionBPublication.digest(job.raw()));
            // Pair and source windows are derived from immutable server-owned LOCK receipts.
            var pair=OptionBPublication.publish(a.packageId(),artifactId,OptionBPublication.digest(job.raw()),expectedNativeIdentity,sources(a),a.maximumFrames(),a.maximumBytes(),scratch,typedStorage,()->{gate();requireLease(claimed);});
            finish(job,a,artifactId,pair);
        }catch(Exception failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();LOG.warn("Option B assembly failed; original LOCKs preserved; reconcile uncommitted typed objects for film {}",artifactId,failure);
            if(job!=null)try{jdbc.sql("""
                update episode_director_film_job set status='ERROR',lease_until=null,error='Option B assembly failed; operator audit required.',updated_at=now()
                where package_id=:pkg and render_ids=:raw and status='RUNNING' and attempts=:attempt and lease_until=:lease and lease_until>clock_timestamp()
                """).param("pkg",job.packageId()).param("raw",job.raw()).param("attempt",job.attempt()).param("lease",job.lease()).update();}catch(Exception db){LOG.error("Assembly failure receipt not updated",db);}
        }finally{cleanup(scratch);}
        // Never delete a possible committed canonical or playback object after an ambiguous DB outcome.
    }
    private void cleanup(Path scratch){if(scratch!=null)try(var files=Files.walk(scratch)){for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}catch(IOException ex){LOG.warn("Option B scratch cleanup failed",ex);}}
    /** Internal downstream read, deliberately not an authentication method. Caller owns auth. */
    Master readyMaster(UUID pkg,int expectedShots){if(!enabled())return null;return tx.execute(s->{Ready r=readyPairInSnapshot(pkg,expectedShots);return r==null?null:r.playback();});}
    private Ready readyPairInSnapshot(UUID pkg,int expectedShots){
        gate();Job job=findJob(pkg);if(job==null||!"READY".equals(job.state())||job.attempt()!=1||job.lease()!=null||!job.raw().startsWith(READY_PREFIX))return null;
        Completed receipt=decodeCompleted(job.raw());Admission a=receipt.admission();var sequence=verify(a,pkg,false);Master f=film(pkg);
        require(f!=null&&f.equals(receipt.master())&&f.filmId()!=null&&(KEY_PREFIX+f.filmId()+".mp4").equals(f.objectKey())&&sha(f.sha256())&&f.bytes()>=1024&&f.bytes()<=MediaObjectStore.MAX_FILM_BYTES
                &&f.shots()==expectedShots&&f.shots()==a.inputs().size()&&f.frames()==sequence.frames()&&f.frames()<=a.maximumFrames()&&f.bytes()<=a.maximumBytes()&&f.renderIds().equals(sequence.renderIds()),"MASTER_RECEIPT_DRIFT");
        var pair=receipts.master(pkg,f.filmId());require(pair.sha256().equals(receipt.pairReceiptSha256()),"OPTION_B_MASTER_RECEIPT_DRIFT");
        validatePair(a,f.filmId(),encode(a),pair.value());var b=pair.value().playback().blob();
        require(f.objectKey().equals(b.key())&&f.sha256().equals(b.sha256())&&f.bytes()==b.bytes()&&f.frames()==b.frames(),"PLAYBACK_COMPATIBILITY_ROW_DRIFT");
        return new Ready(f,pair);
    }
    private Ready requireReady(UUID pkg,int expectedShots){Ready ready=readyPairInSnapshot(pkg,expectedShots);require(ready!=null,"OPTION_B_MASTER_NOT_READY");return ready;}
    private int shotCount(UUID pkg){return jdbc.sql("select shot_count from episode_package_import where id=:pkg").param("pkg",pkg).query(Integer.class).single();}
    private boolean canExtract(Ready r){return r!=null&&r.playback().bytes()<=OptionBPublication.REEL_SOURCE_LIMIT&&r.pair().value().canonical().blob().bytes()<=OptionBPublication.REEL_SOURCE_LIMIT;}
    private void requireOwner(UUID pkg,DirectorIdentity.Actor actor){require(pkg!=null&&jdbc.sql("""
        select exists(select 1 from episode_package_import where id=:pkg and director_issuer=:issuer and director_subject=:subject)
        """).param("pkg",pkg).param("issuer",actor.issuer()).param("subject",actor.subject()).query(Boolean.class).single(),"OPTION_B_DIRECTOR_OWNER_REQUIRED");}
    Status status(UUID pkg){gate();var actor=DirectorIdentity.requireDirector();return tx.execute(s->{
        requireOwner(pkg,actor);Scope scope=ScenePlanDirectorReviewService.readScope(jdbc,pkg,false);Job job=findJob(pkg);
        if(job==null)return new Status("NOT_ADMITTED",null,null,null,false,null);
        Admission a="READY".equals(job.state())?decodeCompleted(job.raw()).admission():decode(job.raw());
        require(pkg.equals(a.packageId())&&scope.sourceSha256().equals(a.sourceSha256())&&scope.episodeKey().equals(a.episodeKey()),"ASSEMBLY_ADMISSION_IDENTITY_DRIFT");
        Ready r="READY".equals(job.state())?requireReady(pkg,scope.shotCount()):null;
        CanonicalView cv=null;if(r!=null){var c=r.pair().value().canonical();var b=c.blob();cv=new CanonicalView(LosslessCanonicalMaster.VERSION,b.sha256(),b.bytes(),b.frames(),b.channels(),c.pcmSha256(),b.nativeReceiptSha256(),r.pair().sha256());}
        return new Status(job.state(),a.dependencySha256(),a.requestId(),r==null?null:r.playback(),canExtract(r),cv);
    });}
    OptionBPublication.Blob authorizedArtifact(UUID pkg,UUID version,boolean canonical){gate();var actor=DirectorIdentity.requireDirector();return tx.execute(s->{
        requireOwner(pkg,actor);Scope scope=ScenePlanDirectorReviewService.readScope(jdbc,pkg,false);Ready r=requireReady(pkg,scope.shotCount());require(r.playback().filmId().equals(version),"MASTER_NOT_READY_OR_CHANGED");return canonical?r.pair().value().canonical().blob():r.pair().value().playback().blob();
    });}
    private void requireReelAudit(UUID pkg,UUID audit,UUID reel,boolean vertical){
        String route="/api/v1/episode-packages/"+pkg+"/reels/"+(vertical?reel+"/vertical/package":"extract");
        String key=vertical?com.architecturalthinking.mediaos.system.OptionBAuditAction.verticalPackageKey(pkg,reel)
                :("POST_"+route.replaceAll("[^A-Za-z0-9]+","_")).toUpperCase(Locale.ROOT);
        require(audit!=null&&jdbc.sql("select exists(select 1 from production_preflight_audit where id=:audit and passed=true and scope='ALL' and action_key=:action)").param("audit",audit).param("action",key).query(Boolean.class).single(),"OPTION_B_REEL_AUDIT_REQUIRED");
    }
    private void requireNoFailedDerivatives(UUID pkg){require(!jdbc.sql("""
        select exists(select 1 from episode_reel where package_id=:pkg and state='FAILED')
            or exists(select 1 from episode_reel_vertical v join episode_reel r on r.id=v.reel_id where r.package_id=:pkg and v.state='FAILED')
        """).param("pkg",pkg).query(Boolean.class).single(),"OPTION_B_ORPHAN_RECONCILIATION_REQUIRED");}
    void requireReelAdmission(UUID pkg,int count,UUID film,String sha,UUID audit){gate();requireReelAudit(pkg,audit,null,false);tx.execute(s->{requireNoFailedDerivatives(pkg);Ready r=requireReady(pkg,count);require(canExtract(r)&&film.equals(r.playback().filmId())&&sha.equals(r.playback().sha256()),"OPTION_B_REEL_ADMISSION_DRIFT");return null;});}
    void requireVerticalAdmission(UUID pkg,UUID reel,UUID audit){gate();requireReelAudit(pkg,audit,reel,true);tx.execute(s->{requireNoFailedDerivatives(pkg);Ready r=requireReady(pkg,shotCount(pkg));require(canExtract(r),"OPTION_B_VERTICAL_SOURCE_BUDGET");reelReceipt(r,pkg,reel,true);return null;});}
    private record ReelRow(UUID film,String master,String title,int first,int end,String state,UUID audit,String key,String sha,long bytes){}
    private ReelRow reelRow(UUID pkg,UUID reel){return jdbc.sql("""
        select film_id,master_sha256,title,start_frame,end_frame,state,audit_id,object_key,sha256,byte_count from episode_reel where package_id=:pkg and id=:reel
        """).param("pkg",pkg).param("reel",reel).query((r,n)->new ReelRow(r.getObject(1,UUID.class),r.getString(2),r.getString(3),r.getInt(4),r.getInt(5),r.getString(6),r.getObject(7,UUID.class),r.getString(8),r.getString(9),r.getLong(10))).optional().orElseThrow(()->blocked("OPTION_B_REEL_MISSING"));}
    private OptionBReceiptRepository.Stored<OptionBReceiptRepository.ReelReceipt> reelReceipt(Ready r,UUID pkg,UUID reel,boolean locked){
        ReelRow row=reelRow(pkg,reel);require((locked?"LOCKED".equals(row.state()):Set.of("READY","LOCKED").contains(row.state()))&&r.playback().filmId().equals(row.film())&&r.playback().sha256().equals(row.master()),"OPTION_B_REEL_PARENT_DRIFT");
        requireReelAudit(pkg,row.audit(),null,false);var saved=receipts.reel(pkg,row.film(),reel,r.pair().sha256());var d=saved.value().derivative();var b=d.blob();
        require(saved.value().auditId().equals(row.audit())&&d.first()==row.first()&&d.end()==row.end()&&b.key().equals(row.key())&&b.sha256().equals(row.sha())&&b.bytes()==row.bytes(),"OPTION_B_REEL_RECEIPT_DRIFT");
        OptionBPublication.checkDerivative(r.pair().value().canonical(),d);typedHead(b);return saved;
    }
    OptionBPublication.Blob requireReelReceipt(UUID pkg,UUID reel){gate();return tx.execute(s->reelReceipt(requireReady(pkg,shotCount(pkg)),pkg,reel,false).value().derivative().blob());}
    private void requireReelLease(UUID pkg,UUID reel,UUID film,String sha,int first,int end,UUID audit,OffsetDateTime lease){
        gate();requireReelAudit(pkg,audit,null,false);require(lease!=null&&jdbc.sql("""
            select exists(select 1 from episode_reel where package_id=:pkg and id=:reel and film_id=:film and master_sha256=:sha and start_frame=:first and end_frame=:end and audit_id=:audit and state='RUNNING' and lease_until=:lease and lease_until>clock_timestamp())
            """).param("pkg",pkg).param("reel",reel).param("film",film).param("sha",sha).param("first",first).param("end",end).param("audit",audit).param("lease",lease).query(Boolean.class).single(),"OPTION_B_REEL_LEASE_LOST");
    }
    void processCanonicalReel(UUID pkg,UUID reel,UUID film,String sha,int first,int end,UUID audit,OffsetDateTime lease)throws IOException,InterruptedException{
        OptionBPublication.Fence fence=()->requireReelLease(pkg,reel,film,sha,first,end,audit,lease);
        Ready ready=tx.execute(s->{requireReelLease(pkg,reel,film,sha,first,end,audit,lease);Ready r=requireReady(pkg,shotCount(pkg));require(canExtract(r)&&film.equals(r.playback().filmId())&&sha.equals(r.playback().sha256()),"OPTION_B_REEL_PARENT_DRIFT");return r;});
        store.requireWritable();UUID artifactId=OptionBPublication.artifactIdentity(OptionBPublication.Kind.REEL,pkg,reel,OptionBPublication.digest(audit.toString()));Path scratch=Files.createTempDirectory("mediaos-option-b-reel-").toAbsolutePath();
        try{
            var d=OptionBPublication.publishReel(ready.pair().value(),artifactId,first,end,scratch,typedStorage,fence);var b=d.blob();
            tx.execute(s->{lockMediaLane();Ready current=requireReady(pkg,shotCount(pkg));require(current.equals(ready),"OPTION_B_REEL_PARENT_DRIFT");requireReelLease(pkg,reel,film,sha,first,end,audit,lease);typedHead(b);
                require(jdbc.sql("""
                    update episode_reel set state='READY',object_key=:key,sha256=:artifact,byte_count=:bytes,method='TECHNICAL_ENCODE',lease_until=null,issue=null,updated_at=now()
                    where package_id=:pkg and id=:reel and film_id=:film and master_sha256=:sha and start_frame=:first and end_frame=:end and audit_id=:audit and state='RUNNING' and lease_until=:lease and lease_until>clock_timestamp()
                    """).param("key",b.key()).param("artifact",b.sha256()).param("bytes",b.bytes()).param("pkg",pkg).param("reel",reel).param("film",film).param("sha",sha).param("first",first).param("end",end).param("audit",audit).param("lease",lease).update()==1,"OPTION_B_REEL_LEASE_LOST");
                receipts.insertReel(new OptionBReceiptRepository.ReelReceipt(pkg,film,reel,audit,current.pair().sha256(),d));return null;});
        }catch(IOException|InterruptedException|RuntimeException ex){LOG.warn("Option B Reel publication failed; reconcile possible typed artifact {}",artifactId,ex);throw ex;}finally{cleanup(scratch);}
    }
    private record VerticalRow(String sourceSha,String state,UUID audit,String key,String sha,long bytes,Integer focus){}
    private VerticalRow verticalRow(UUID reel){return jdbc.sql("""
        select source_sha256,state,audit_id,object_key,sha256,byte_count,focus_start_frame from episode_reel_vertical where reel_id=:reel and template_version='AT_VERTICAL_V2'
        """).param("reel",reel).query((r,n)->new VerticalRow(r.getString(1),r.getString(2),r.getObject(3,UUID.class),r.getString(4),r.getString(5),r.getLong(6),(Integer)r.getObject(7))).optional().orElseThrow(()->blocked("OPTION_B_VERTICAL_MISSING"));}
    private void requireVerticalLease(UUID pkg,UUID reel,String source,UUID audit,OffsetDateTime lease,String title){
        gate();requireReelAudit(pkg,audit,reel,true);require(lease!=null&&jdbc.sql("""
            select exists(select 1 from episode_reel_vertical v join episode_reel r on r.id=v.reel_id where r.package_id=:pkg and r.id=:reel and r.state='LOCKED' and r.title=:title and r.sha256=:source and v.source_sha256=:source and v.template_version='AT_VERTICAL_V2' and v.focus_start_frame is null and v.audit_id=:audit and v.state='RUNNING' and v.lease_until=:lease and v.lease_until>clock_timestamp())
            """).param("pkg",pkg).param("reel",reel).param("title",title).param("source",source).param("audit",audit).param("lease",lease).query(Boolean.class).single(),"OPTION_B_VERTICAL_LEASE_LOST");
    }
    private record VerticalParent(Ready ready,OptionBReceiptRepository.Stored<OptionBReceiptRepository.ReelReceipt> reel){}
    private VerticalParent verticalParent(UUID pkg,UUID reel){Ready r=requireReady(pkg,shotCount(pkg));require(canExtract(r),"OPTION_B_VERTICAL_SOURCE_BUDGET");return new VerticalParent(r,reelReceipt(r,pkg,reel,true));}
    void processCanonicalVertical(UUID pkg,UUID reel,String source,String title,UUID audit,OffsetDateTime lease)throws IOException,InterruptedException{
        OptionBPublication.Fence fence=()->requireVerticalLease(pkg,reel,source,audit,lease,title);
        VerticalParent parent=tx.execute(s->{requireVerticalLease(pkg,reel,source,audit,lease,title);return verticalParent(pkg,reel);});
        store.requireWritable();UUID artifactId=OptionBPublication.artifactIdentity(OptionBPublication.Kind.VERTICAL,pkg,reel,OptionBPublication.digest(audit.toString()));Path scratch=Files.createTempDirectory("mediaos-option-b-vertical-").toAbsolutePath();
        try{
            var v=OptionBPublication.publishVertical(parent.ready().pair().value(),parent.reel().value().derivative(),artifactId,title,scratch,typedStorage,fence);var b=v.blob();
            tx.execute(s->{lockMediaLane();VerticalParent current=verticalParent(pkg,reel);require(parent.equals(current),"OPTION_B_VERTICAL_PARENT_DRIFT");requireVerticalLease(pkg,reel,source,audit,lease,title);typedHead(b);
                require(jdbc.sql("""
                    update episode_reel_vertical set state='READY',object_key=:key,sha256=:sha,byte_count=:bytes,lease_until=null,issue=null,updated_at=now()
                    where reel_id=:reel and template_version='AT_VERTICAL_V2' and focus_start_frame is null and source_sha256=:source and audit_id=:audit and state='RUNNING' and lease_until=:lease and lease_until>clock_timestamp()
                    """).param("key",b.key()).param("sha",b.sha256()).param("bytes",b.bytes()).param("reel",reel).param("source",source).param("audit",audit).param("lease",lease).update()==1,"OPTION_B_VERTICAL_LEASE_LOST");
                receipts.insertVertical(new OptionBReceiptRepository.VerticalReceipt(pkg,current.ready().playback().filmId(),reel,audit,current.ready().pair().sha256(),current.reel().sha256(),v));return null;});
        }catch(IOException|InterruptedException|RuntimeException ex){LOG.warn("Option B Vertical publication failed; reconcile possible typed artifact {}",artifactId,ex);throw ex;}finally{cleanup(scratch);}
    }
    OptionBPublication.Blob requireVerticalReceipt(UUID pkg,UUID reel){gate();return tx.execute(s->{
        VerticalParent p=verticalParent(pkg,reel);VerticalRow row=verticalRow(reel);ReelRow rr=reelRow(pkg,reel);
        require(Set.of("READY","LOCKED").contains(row.state())&&row.focus()==null&&rr.sha().equals(row.sourceSha()),"OPTION_B_VERTICAL_ROW_DRIFT");requireReelAudit(pkg,row.audit(),reel,true);
        var stored=receipts.vertical(pkg,p.ready().playback().filmId(),reel,p.ready().pair().sha256());var v=stored.value().vertical();var b=v.blob();
        require(stored.value().auditId().equals(row.audit())&&stored.value().reelReceiptSha256().equals(p.reel().sha256())&&b.key().equals(row.key())&&b.sha256().equals(row.sha())&&b.bytes()==row.bytes(),"OPTION_B_VERTICAL_RECEIPT_DRIFT");
        OptionBPublication.checkVertical(p.ready().pair().value().canonical(),p.reel().value().derivative(),v,rr.title());typedHead(b);return b;
    });}
    private static String action(UUID pkg,String operation){return ("POST_/api/v1/episode-packages/"+pkg+"/scene-plan/"+operation).replaceAll("[^A-Za-z0-9]+","_").toUpperCase(Locale.ROOT);}
    private void requireAudit(UUID pkg,UUID audit,String operation){require(audit!=null&&jdbc.sql("select exists(select 1 from production_preflight_audit where id=:audit and passed=true and scope='ALL' and action_key=:action)")
            .param("audit",audit).param("action",action(pkg,operation)).query(Boolean.class).single(),"EXACT_ASSEMBLY_PREFLIGHT_REQUIRED");}
    private void requireCurrentAudit(UUID pkg,UUID audit,String operation,HttpServletRequest req){require(req!=null&&"POST".equals(req.getMethod())
            &&(req.getContextPath()+"/api/v1/episode-packages/"+pkg+"/scene-plan/"+operation).equals(req.getRequestURI())
            &&req.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> m&&Objects.equals(audit,m.get("auditId")),"ASSEMBLY_HTTP_AUDIT_MISMATCH");}
    private static IllegalStateException blocked(String reason){return new IllegalStateException(reason);}
    private static void require(boolean value,String reason){if(!value)throw blocked(reason);}
}
