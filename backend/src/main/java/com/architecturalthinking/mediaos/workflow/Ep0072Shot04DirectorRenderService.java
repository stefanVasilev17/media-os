package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.RemotionRenderController;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing.*;

/** Dedicated EP0072/SHOT04 path. Dedicated isolated challenge and signature path. */
@Service
public class Ep0072Shot04DirectorRenderService {
    private final JdbcClient jdbc;
    private final RemotionRenderController renders;
    private final MediaObjectStore storage;
    private final EpisodePackageCueTimingVerifier verifier;
    private final String approvedCommit;
    private final com.architecturalthinking.mediaos.control.ControlAutonomousService engineering;

    public Ep0072Shot04DirectorRenderService(JdbcClient jdbc, RemotionRenderController renders,
            MediaObjectStore storage, EpisodePackageCueTimingVerifier verifier,
            @Value("${RAILWAY_GIT_COMMIT_SHA:}") String approvedCommit,
            com.architecturalthinking.mediaos.control.ControlAutonomousService engineering) {
        this.jdbc=jdbc; this.renders=renders; this.storage=storage; this.verifier=verifier; this.approvedCommit=approvedCommit;
        this.engineering=engineering;
    }

    public record CpuRequest(UUID requestId,String expectedNarrationSha256,String expectedSourceCommit,
                             UUID expectedVoiceTakeId,int maximumFrames,Boolean confirmCpuRender,UUID sourceRevisionId) {}
    public record Readiness(boolean ready,String episodeKey,String shotKey,String packageId,String selectedTakeId,
                            String narrationSha256,String sourceSha256,int durationInFrames,Map<String,Integer> cueFrames,
                            String expectedSourceCommit,List<String> blockers,String nextAction) {}
    private record Selected(String sourceSha,String story,int revision,String narration,UUID takeId,
                            String alignment,BigDecimal duration,String objectKey,String audioSha,String spokenSha,
                            String contentType,String outputFormat,boolean unresolved) {}

    private UUID ownedShot(UUID packageId, boolean lock) {
        var actor=DirectorIdentity.requireDirector();
        if(!UUID.fromString(PACKAGE).equals(packageId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"EP0072 SHOT04 not found for this Director.");
        String sql="""
                select s.id from episode_package_shot s join episode_package_import p on p.id=s.package_id
                where p.id=:packageId and p.episode_key='EP0072' and s.shot_key='SHOT04'
                  and p.director_issuer=:issuer and p.director_subject=:subject
                """ + (lock?" for update of s":"");
        return jdbc.sql(sql).param("packageId",packageId).param("issuer",actor.issuer()).param("subject",actor.subject())
                .query(UUID.class).optional().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"EP0072 SHOT04 not found for this Director."));
    }

    private Selected selected(UUID shotId, UUID packageId) {
        return jdbc.sql("""
                select p.source_sha256,s.original_visual_story::text as story,r.revision,r.narration,t.id as take_id,
                       t.generated_alignment::text as alignment,t.duration_seconds,t.audio_object_key,t.audio_sha256,
                       t.generated_alignment->>'mediaos_spoken_script_sha256' as spoken_sha,t.content_type,t.output_format,
                       exists(select 1 from episode_package_voice_request req where req.shot_id=s.id and req.status in ('IN_FLIGHT','UNCERTAIN')) as unresolved
                  from episode_package_import p
                  join episode_package_shot s on s.package_id=p.id and s.shot_key='SHOT04' and s.id=:shot
                  join lateral(select revision,narration from episode_package_shot_revision where shot_id=s.id order by revision desc limit 1) r on true
                  join lateral(select take_id from episode_package_voice_choice where shot_id=s.id and revision=r.revision order by selected_at desc,id desc limit 1) choice on true
                  join episode_package_voice_take t on t.id=choice.take_id and t.shot_id=s.id and t.revision=r.revision
                 where p.id=:packageId and p.episode_key='EP0072'
                   and t.storage_status='OBJECT_VERIFIED' and t.audio_sha256 ~ '^[a-f0-9]{64}$'
                   and t.audio_size_bytes between 512 and 25165824
                """).param("shot",shotId).param("packageId",packageId)
                .query((rs,row)->new Selected(rs.getString("source_sha256"),rs.getString("story"),rs.getInt("revision"),rs.getString("narration"),
                        rs.getObject("take_id",UUID.class),rs.getString("alignment"),rs.getBigDecimal("duration_seconds"),rs.getString("audio_object_key"),
                        rs.getString("audio_sha256"),rs.getString("spoken_sha"),rs.getString("content_type"),rs.getString("output_format"),rs.getBoolean("unresolved")))
                .optional().orElse(null);
    }

    record Previous(String key,String sha,long bytes) {}

    /** Exact owner-scoped SHOT03 V5 lock and immutable video manifest. */
    private Previous previous(UUID packageId){
        var actor=DirectorIdentity.requireDirector();
        Previous result=jdbc.sql("""
            select r.video_object_key,r.video_sha256,r.video_object_bytes
              from episode_director_shot_lock l
              join episode_package_import p on p.id=l.package_id
              join remotion_render r on r.id=l.render_id
             where p.id=:package and p.episode_key='EP0072' and p.source_sha256=:source
               and p.director_issuer=:issuer and p.director_subject=:subject
               and l.shot_key='SHOT03' and l.render_id=:render
               and r.project_id='11111111-1111-1111-1111-111111111111'::uuid and r.episode_id is null
               and r.composition_id='EP0072-SHOT03-LOCAL-TRUST-V1-VISUAL' and r.profile='REVIEW' and r.status='SUCCEEDED'
               and r.width=1920 and r.height=1080 and r.fps=30 and r.duration_in_frames=846
               and r.input_props->>'episodeKey'='EP0072' and r.input_props->>'shotKey'='SHOT03'
               and r.input_props->>'packageId'=p.id::text and r.input_props->>'sourceSha256'=:source
               and r.input_props->>'expectedSourceCommit'=:previousCommit
               and r.input_props->>'narrationSha256'='9a1258647d84c540ced49771ac50de5ade12284db6f3af42d2069bd9e5522b82'
               and r.input_props->>'visualContract'='LOCAL-TRUST-V1'
               and r.input_props->>'renderPurpose'='DIRECTOR_REVIEW'
               and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
               and r.video_object_key=:key and r.video_sha256=:sha and r.video_object_bytes=:bytes
               and exists(select 1 from episode_director_shot_lock a where a.package_id=p.id
                     and a.shot_key='SHOT01' and a.render_id='f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4'::uuid)
               and exists(select 1 from episode_director_shot_lock a where a.package_id=p.id
                     and a.shot_key='SHOT02' and a.render_id='2c67e4b3-45e2-4fc5-a479-a233ba4005ec'::uuid)
               and not exists(select 1 from episode_director_shot_lock a where a.package_id=p.id and a.shot_key not in ('SHOT01','SHOT02','SHOT03','SHOT04'))
            """).param("package",packageId).param("source",SOURCE_SHA).param("issuer",actor.issuer()).param("subject",actor.subject())
            .param("render",UUID.fromString(PREVIOUS_RENDER)).param("previousCommit",PREVIOUS_COMMIT)
            .param("key",MediaObjectStore.videoKey(UUID.fromString(PREVIOUS_RENDER)))
            .param("sha",PREVIOUS_VIDEO_SHA).param("bytes",PREVIOUS_BYTES)
            .query((rs,i)->new Previous(rs.getString(1),rs.getString(2),rs.getLong(3))).optional().orElse(null);
        if(result==null)return null;
        try{storage.verifyVideoManifest(result.key(),result.sha(),result.bytes());return result;}
        catch(Exception unavailable){return null;}
    }
    public record SourceRevision(UUID id,UUID lockedRenderId,String baseCommit,UUID runId,String message,String status,String phase,String summary,Integer prNumber,String commitSha,boolean legacyRender) {}
    public record SceneState(boolean enabled,List<SourceRevision> revisions) {}
    public SceneState scene(UUID packageId){
        var shot=ownedShot(packageId,false);
        var items=jdbc.sql("""
                select s.id,s.locked_render_id,s.base_commit,r.id,r.instruction,r.state,r.phase,r.summary,r.pr_number,r.commit_sha
                from ep0072_shot04_source_revision s left join ep0072_shot04_source_correction c on c.revision_id=s.id
                left join ai_engineering_run r on r.id=c.run_id and r.actor_id=s.actor_id
                where s.shot_id=:shot and s.actor_id=:actor order by s.created_at desc,s.id desc limit 50
                """).param("shot",shot).param("actor",DirectorIdentity.requireDirector().auditName()).query((r,i)->new SourceRevision(
                r.getObject(1,UUID.class),r.getObject(2,UUID.class),r.getString(3),r.getObject(4,UUID.class),r.getString(5),
                r.getString(6),r.getString(7),r.getString(8),r.getObject(9,Integer.class),r.getString(10),true)).list();
        return new SceneState(engineering.sourceRevisionAvailable(engineering.sceneBaseCommit()),items);
    }
    @Transactional
    public UUID fork(UUID packageId,UUID auditId){
        return fork(packageId,auditId,"/scene-chat/source-revisions");
    }
    @Transactional
    public UUID fork(UUID packageId,UUID auditId,String auditRoute){
        var shot=ownedShot(packageId,true);
        requireAudit(packageId,auditRoute,auditId);
        if(!engineering.sourceRevisionAvailable(engineering.sceneBaseCommit()))throw blocked("Pinned DeepSeek engineering is unavailable.");
        var take=selected(shot,packageId);
        if(take==null||take.unresolved()||!NARRATION_SHA.equals(take.spokenSha())||!NARRATION_SHA.equals(EpisodePackageValidator.sha256(take.narration()))
                ||!SOURCE_SHA.equals(take.sourceSha())||!supportedReviewAudio(take.contentType(),take.outputFormat())
                ||!verifier.verify(take.narration(),take.story(),take.alignment(),take.duration()).verified())throw blocked("The approved SHOT04 voice and cues must be verified first.");
        var locked=jdbc.sql("select render_id from episode_director_shot_lock where package_id=:package and shot_key='SHOT04'")
                .param("package",packageId).query(UUID.class).optional().orElse(null);
        if(locked!=null&&!jdbc.sql("""
                select exists(select 1 from remotion_render r where r.id=:render and r.status='SUCCEEDED' and r.composition_id=:composition
                  and r.input_props->>'packageId'=:package and r.input_props->>'voiceTakeId'=:take
                  and r.input_props->>'audioSha256'=:audio and r.video_object_key is not null)
                """).param("render",locked).param("composition",COMPOSITION).param("package",packageId.toString())
                .param("take",take.takeId().toString()).param("audio",take.audioSha()).query(Boolean.class).single())
            throw blocked("Current approved voice does not match the locked SHOT04 artifact.");
        return jdbc.sql("""
                insert into ep0072_shot04_source_revision(id,shot_id,locked_render_id,voice_take_id,audio_sha,alignment,base_commit,actor_id,audit_id)
                values(:id,:shot,:locked,:take,:audio,cast(:alignment as jsonb),:base,:actor,:audit) returning id
                """).param("id",UUID.randomUUID()).param("shot",shot).param("locked",locked).param("take",take.takeId())
                .param("audio",take.audioSha()).param("alignment",take.alignment()).param("base",approvedCommit)
                .param("actor",DirectorIdentity.requireDirector().auditName()).param("audit",auditId).query(UUID.class).single();
    }
    private void requireAudit(UUID packageId,String suffix,UUID auditId){
        String action=("POST_"+("/api/v1/episode-packages/"+packageId+"/shots/SHOT04"+suffix).replaceAll("[^A-Za-z0-9]+","_")).toUpperCase(java.util.Locale.ROOT);
        if(auditId==null||!jdbc.sql("select exists(select 1 from production_preflight_audit where id=:audit and passed=true and action_key=:action)")
                .param("audit",auditId).param("action",action).query(Boolean.class).single())throw blocked("Verified creation preflight audit required.");
    }
    private static ResponseStatusException blocked(String reason){return new ResponseStatusException(HttpStatus.CONFLICT,reason);}
    private String revisionCommit(UUID packageId,UUID revision,Selected take){
        if(revision==null)return approvedCommit;
        if(take==null)return null;
        return jdbc.sql("""
                select v.commit_sha from ep0072_shot04_renderable_revision v join ep0072_shot04_source_revision s on s.id=v.id
                where v.id=:id and v.package_id=:package and v.voice_take_id=:take and v.audio_sha=:audio and s.actor_id=:actor
                """).param("id",revision).param("package",packageId).param("take",take.takeId()).param("audio",take.audioSha())
                .param("actor",DirectorIdentity.requireDirector().auditName()).query(String.class).optional().orElse(null);
    }
    public Readiness readiness(UUID packageId,UUID revision) { return evaluate(packageId,selected(ownedShot(packageId,false),packageId),revision); }

    static boolean supportedReviewAudio(String contentType,String outputFormat) {
        return outputFormat != null && (("audio/wav".equals(contentType) && outputFormat.startsWith("wav"))
                || ("audio/mpeg".equals(contentType) && outputFormat.startsWith("mp3")));
    }

    private Readiness evaluate(UUID packageId, Selected take,UUID revision) {
        return evaluate(packageId,take,revision,revisionCommit(packageId,revision,take),false);
    }
    private Readiness evaluate(UUID packageId, Selected take,UUID revision,String sourceCommit,boolean reviewedReceipt) {
        var blockers=new ArrayList<String>();
        if(revision!=null&&!reviewedReceipt)blockers.add("ISOLATED_CANDIDATE_EXECUTION_NOT_VERIFIED");
        if(previous(packageId)==null)blockers.add("DIRECTOR_LOCKED_SHOT03_V5_PREDECESSOR_NOT_VERIFIED");
        if(!reviewedReceipt&&revision==null&&Boolean.TRUE.equals(jdbc.sql("select exists(select 1 from episode_director_shot_lock where package_id=:package and shot_key='SHOT04')").param("package",packageId).query(Boolean.class).single()))blockers.add("SHOT04_ALREADY_LOCKED");
        if(take==null) {
            blockers.add("DIRECTOR_APPROVED_CURRENT_TAKE_MISSING");
            return new Readiness(false,"EP0072","SHOT04",packageId.toString(),null,null,SOURCE_SHA,0,Map.of(),sourceCommit,List.copyOf(blockers),"Resolve admission blockers and approve a current revision Take.");
        }
        String narrationSha=EpisodePackageValidator.sha256(take.narration());
        if(!NARRATION_SHA.equals(narrationSha))blockers.add("LOCKED_NARRATION_CHANGED");
        if(!SOURCE_SHA.equals(take.sourceSha()))blockers.add("ORIGINAL_SOURCE_SHA_MISMATCH");
        if(!NARRATION_SHA.equals(take.spokenSha()))blockers.add("SELECTED_AUDIO_NARRATION_SHA_MISMATCH");
        if(take.unresolved())blockers.add("PAID_VOICE_REQUEST_IN_FLIGHT_OR_UNCERTAIN");
        if(take.objectKey()==null||!take.objectKey().startsWith(MediaObjectStore.VOICE_PREFIX+"EP0072/SHOT04/"))blockers.add("APPROVED_TAKE_PRIVATE_OBJECT_MISSING");
        // Private review accepts the exact approved MP3 or PCM WAV source; the worker verifies bytes and codec.
        if(!supportedReviewAudio(take.contentType(),take.outputFormat()))blockers.add("APPROVED_TAKE_AUDIO_FORMAT_UNSUPPORTED");
        if(!storage.writable())blockers.add("P0_PRIVATE_VIDEO_STORAGE_NOT_WRITABLE");
        int frames=0; Map<String,Integer> cueFrames=Map.of();
        try {
            var alignment=verifier.verify(take.narration(),take.story(),take.alignment(),take.duration());
            if(!alignment.verified()) blockers.add("PROVIDER_CUES_NOT_VERIFIED:"+alignment.failureCode());
            else {
                var timeline=Ep0072Shot04Timing.calculate(take.duration(),alignment.cues().stream().map(c->new Ep0072Shot04Timing.Cue(c.beatId(),c.cueAnchor(),c.startSeconds(),c.endSeconds())).toList());
                frames=timeline.durationInFrames();cueFrames=timeline.cueFrames();
            }
        }catch(Exception invalid){blockers.add("REAL_CUE_TIMELINE_INVALID:"+invalid.getMessage());}
        if(sourceCommit==null||!sourceCommit.matches("[a-f0-9]{40}"))blockers.add(revision==null?"SHARED_WORKER_SOURCE_SHA_REQUIRED":"COMMITTED_REVISION_AND_UNCHANGED_APPROVED_TAKE_REQUIRED");
        else if(!Boolean.TRUE.equals(jdbc.sql("""
                    select exists(select 1 from episode_factory_worker_capability where source_commit=:sha and build_checked=true
                    and last_heartbeat_at>now()-interval '120 seconds' and bundled_scenes @> '["EP0072-SHOT04"]'::jsonb)
                    """).param("sha",sourceCommit).query(Boolean.class).single()))blockers.add("MATCHING_SHOT04_SCENE_NOT_PROVED_BY_SHARED_WORKER");
        return new Readiness(blockers.isEmpty(),"EP0072","SHOT04",packageId.toString(),take.takeId().toString(),narrationSha,take.sourceSha(),frames,cueFrames,sourceCommit,List.copyOf(blockers),
                blockers.isEmpty()?"An explicit Director CPU approval may queue one private SHOT04 review render; publication is not approved.":"Resolve all blockers; no CPU render authorized.");
    }

    public Map<String,Object> latest(UUID packageId,UUID revision) {
        UUID shotId=ownedShot(packageId,false);
        if(revision!=null){
            var id=jdbc.sql("""
                select r.id from remotion_render r join ep0072_shot04_source_revision s on s.id::text=r.input_props->>'sourceRevisionId'
                where s.id=:rev and s.shot_id=:shot and s.actor_id=:actor and r.composition_id=:composition
                order by r.created_at desc,r.id desc limit 1
                """).param("rev",revision).param("shot",shotId).param("actor",DirectorIdentity.requireDirector().auditName())
                .param("composition",COMPOSITION).query(UUID.class).optional();
            return id.map(renders::render).orElseGet(()->Map.of("status","EMPTY","compositionId",COMPOSITION));
        }
        Selected take=selected(shotId,packageId);
        if(take==null)return Map.of("status","EMPTY","compositionId",COMPOSITION);
        var actor=DirectorIdentity.requireDirector();
        UUID id=jdbc.sql("""
                select r.id from remotion_render r join episode_package_import p on p.id::text=r.input_props->>'packageId'
                 where p.id=:packageId and p.episode_key='EP0072' and p.source_sha256=:source and p.director_issuer=:issuer and p.director_subject=:subject
                   and r.project_id='11111111-1111-1111-1111-111111111111'::uuid and r.episode_id is null and r.composition_id=:composition and r.profile='REVIEW'
                   and (r.input_props->>'expectedSourceCommit'=:commit or
                        (r.id='e1f4ea50-367c-4232-a224-f07a310d26f8'::uuid and r.status='SUCCEEDED'
                         and r.input_props->>'expectedSourceCommit'='21e8f31db213c8f1eee854d29f62d5fb7710ea5a'
                         and r.input_props->>'sourceSha256'=:source and r.duration_in_frames=1593 and r.video_object_bytes=3503900))
                   and r.input_props->>'shotKey'='SHOT04' and not (r.input_props ?? 'sourceRevisionId')
                   and r.input_props->>'voiceTakeId'=:take and r.input_props->>'narrationSha256'=:narration
                 order by r.created_at desc,r.id desc limit 1
                """).param("packageId",packageId).param("source",SOURCE_SHA).param("issuer",actor.issuer()).param("subject",actor.subject()).param("composition",COMPOSITION)
                .param("commit",approvedCommit).param("take",take.takeId().toString()).param("narration",NARRATION_SHA)
                .query(UUID.class).optional().orElse(null);
        if(id==null)return Map.of("status","EMPTY","compositionId",COMPOSITION);
        var receipt=new LinkedHashMap<>(renders.render(id));
        boolean matchingCommit=Boolean.TRUE.equals(jdbc.sql("""
                select coalesce(input_props->>'expectedSourceCommit'=:commit,false) from remotion_render where id=:id
                """).param("commit",approvedCommit).param("id",id).query(Boolean.class).single());
        receipt.put("currentSourceCommit",matchingCommit);
        return receipt;
    }

    // Prepare the same exact approved SHOT04 inputs even before its first successful render.
    ReviewedSceneRenderService.Manifest reviewedInputs(UUID releaseId,String source,ProductionMemoryService memory){
        UUID packageId=UUID.fromString(PACKAGE),shot=ownedShot(packageId,true);
        String actor=DirectorIdentity.requireDirector().auditName();
        var receipt=jdbc.sql("""
            select revision_id,snapshot->>'take',snapshot->>'audio',snapshot->>'scriptRevision',snapshot->>'lock'
            from director_scene_ready_release where id=:id and actor_id=:actor and shot_id=:shot
              and coalesce(runtime_commit,commit_sha)=:source
            """).param("id",releaseId).param("actor",actor).param("shot",shot).param("source",source)
            .query((r,n)->new ReviewedInput(r.getObject(1,UUID.class),r.getString(2),r.getString(3),r.getString(4),r.getString(5)))
            .optional().orElseThrow(()->blocked("Current exact reviewed scene receipt required."));
        Selected take=selected(shot,packageId);
        if(take==null||!take.takeId().toString().equals(receipt.take())||!take.audioSha().equals(receipt.audio())
                ||!Integer.toString(take.revision()).equals(receipt.scriptRevision()))throw blocked("Approved current Take changed.");
        Readiness ready=evaluate(packageId,take,receipt.revision(),source,true);
        if(!ready.ready())throw blocked("Reviewed SHOT04 admission: "+String.join(";",ready.blockers()));
        Previous previous=previous(packageId);
        if(previous==null)throw blocked("Locked predecessor not verified.");
        // Same project-scoped creation and visual-memory policies as the original audited SHOT04 route.
        String action=("POST_"+("/api/v1/episode-packages/"+packageId+"/shots/SHOT04/ep0072-render").replaceAll("[^A-Za-z0-9]+","_")).toUpperCase(java.util.Locale.ROOT);
        var audit=memory.preflight("ALL",action,ProductionOverviewService.EPISODE_ID);
        if(!(audit.get("auditId") instanceof UUID auditId)||!Boolean.TRUE.equals(audit.get("passed")))throw blocked("Creation preflight required.");
        requireAudit(packageId,"/ep0072-render",auditId);
        memory.preflight("VISUAL","REMOTION_RENDER_"+COMPOSITION.replaceAll("[^A-Za-z0-9]+","_").toUpperCase(java.util.Locale.ROOT),ProductionOverviewService.EPISODE_ID);
        Map<String,Object> props=manifest(packageId,take,ready,previous,UUID.randomUUID(),auditId,receipt.revision());
        UUID locked=receipt.lock()==null?null:UUID.fromString(receipt.lock());
        return new ReviewedSceneRenderService.Manifest(locked,null,COMPOSITION,"EP0072_SHOT04_LOCAL_TRUST_V1_REVIEW",
            "EP0072-SHOT04",ready.durationInFrames(),props);
    }
    private record ReviewedInput(UUID revision,String take,String audio,String scriptRevision,String lock){}
    private Map<String,Object> manifest(UUID packageId,Selected take,Readiness ready,Previous previous,UUID requestId,UUID auditId,UUID revision){
        Map<String,Object> props=new LinkedHashMap<>();
        props.put("durationInFrames",ready.durationInFrames());props.put("sourceSha256",SOURCE_SHA);props.put("visualContract",VISUAL_CONTRACT);props.put("worldStartFrame",0);props.put("previewOnly",false);props.put("renderPurpose","DIRECTOR_REVIEW");
        props.put("audioOffsetFrames",LEAD);props.put("previousRenderId",PREVIOUS_RENDER);props.put("previousSourceCommit",PREVIOUS_COMMIT);
        props.put("previousFrameCount",PREVIOUS_FRAMES);props.put("previousLastEncodedFrame",PREVIOUS_FRAMES-1);props.put("previousVideoSha256",previous.sha());props.put("previousPngSha256",PREVIOUS_PNG_SHA);
        props.put("voiceTakeId",ready.selectedTakeId());props.put("scriptRevision",take.revision());props.put("narrationSha256",NARRATION_SHA);props.put("cueFrames",ready.cueFrames());props.put("audioSha256",take.audioSha());
        props.put("episodeKey","EP0072");props.put("shotKey","SHOT04");props.put("expectedSourceCommit",ready.expectedSourceCommit());props.put("packageId",packageId.toString());props.put("directorCpuApproved",true);props.put("renderRequestId",requestId.toString());props.put("preflightAuditId",auditId.toString());
        if(revision!=null)props.put("sourceRevisionId",revision.toString());
        return props;
    }

    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Map<String,Object> queue(UUID packageId,CpuRequest request,UUID auditId) {
        UUID shotId=ownedShot(packageId,true); // Same lock as Voice Studio save/approve; all following reads are current.
        if(auditId==null||request==null||request.requestId()==null||!Boolean.TRUE.equals(request.confirmCpuRender())||request.expectedVoiceTakeId()==null||request.maximumFrames()<MIN_FRAMES||request.maximumFrames()>MAX_FRAMES)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Explicit audited Director approval required.");
        requireAudit(packageId,"/ep0072-render",auditId);
        Selected take=selected(shotId,packageId); Readiness ready=evaluate(packageId,take,request.sourceRevisionId());
        if(!ready.ready()||!Objects.equals(ready.expectedSourceCommit(),request.expectedSourceCommit())||ready.durationInFrames()>request.maximumFrames()||!Objects.equals(ready.selectedTakeId(),request.expectedVoiceTakeId().toString())||!Objects.equals(ready.narrationSha256(),request.expectedNarrationSha256()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Render preflight changed or blocked: "+String.join(";",ready.blockers()));
        // Any in-flight render or completed render for this exact revision/take is protected. A failed job needs an explicit new request.
        if(Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render where composition_id=:composition and project_id='11111111-1111-1111-1111-111111111111'::uuid and input_props->>'packageId'=:packageId
                    and (status in ('QUEUED','RUNNING') or (status='SUCCEEDED' and input_props->>'voiceTakeId'=:take
                        and input_props->>'expectedSourceCommit'=:commit and input_props->>'sourceRevisionId' is not distinct from :revision) or input_props->>'renderRequestId'=:request))
                """).param("composition",COMPOSITION).param("packageId",packageId.toString()).param("take",ready.selectedTakeId()).param("commit",ready.expectedSourceCommit()).param("revision",request.sourceRevisionId()==null?null:request.sourceRevisionId().toString()).param("request",request.requestId().toString()).query(Boolean.class).single()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Existing render/request found; inspect status instead of repeating CPU work.");
        Previous previous=previous(packageId);
        if(previous==null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Locked SHOT03 V5 predecessor not verified.");
        Map<String,Object> props=manifest(packageId,take,ready,previous,request.requestId(),auditId,request.sourceRevisionId());
        var receipt=new LinkedHashMap<>(renders.ensureVerifiedEp0072Shot04Preview(props));
        receipt.put("currentSourceCommit",true);
        return receipt;
    }
}

