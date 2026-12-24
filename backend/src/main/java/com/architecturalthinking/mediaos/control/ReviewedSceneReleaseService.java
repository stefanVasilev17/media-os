package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@Service
public class ReviewedSceneReleaseService {
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(ReviewedSceneReleaseService.class);
    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    private final ControlGitHubService github;
    private final ControlRailwayProduction railway;
    private final boolean enabled;
    @Value("${MEDIA_OS_DYNAMIC_SCENE_RUNTIME_ENABLED:false}") private boolean dynamicEnabled;
    @Value("${RAILWAY_GIT_COMMIT_SHA:}") private String runningCommit="";
    public ReviewedSceneReleaseService(JdbcClient jdbc,PlatformTransactionManager manager,ControlGitHubService github,
            ControlRailwayProduction railway,@Value("${mediaos.ai.control-autonomous.scene-release-enabled:false}") boolean enabled){
        this.jdbc=jdbc;this.tx=new TransactionTemplate(manager);this.github=github;this.railway=railway;this.enabled=enabled;
    }
    private static ResponseStatusException denied(String msg){return new ResponseStatusException(HttpStatus.CONFLICT,msg);}
    record Draft(UUID revision,UUID run,String actor,String root,String base,String commit,int pr,String branch,String candidate,String digest){}
    private Draft draft(UUID run,String actor){
        return jdbc.sql("""
            select i.revision_id,r.id,r.actor_id,i.root_commit,i.base_commit,r.commit_sha,r.pr_number,r.branch,r.candidate_json,r.candidate_sha
            from director_scene_release_input i join ai_engineering_run r on r.id=i.run_id and r.actor_id=i.actor_id
            where r.id=:run and r.actor_id=:actor and r.state='READY' and r.phase='DRAFT_PR'
              and r.publication_started and r.pr_number>0 and r.candidate_sha=r.reviewed_sha and not r.cancel_requested
            """).param("run",run).param("actor",actor).query((r,n)->new Draft(r.getObject(1,UUID.class),r.getObject(2,UUID.class),
                r.getString(3),r.getString(4),r.getString(5),r.getString(6),r.getInt(7),r.getString(8),r.getString(9),r.getString(10)))
            .optional().orElseThrow(()->denied("No current published scene draft."));
    }
    private void verify(Draft d){
        if(d.candidate()==null||!ControlFixture.sha(d.candidate()).equals(d.digest()))throw denied("Reviewed candidate digest changed.");
        github.confirmSceneCandidate(d.revision(),d.root(),d.base(),d.pr(),d.commit(),d.branch(),d.candidate());
    }
    public Map<String,Object> status(UUID run){
        String actor=DirectorIdentity.requireDirector().auditName();
        return jdbc.sql("""
            select e.id,e.commit_sha,e.state,coalesce(e.deployment_id,e.runtime_deployment_id),e.diagnostics,
                exists(select 1 from director_scene_ready_release v where v.id=e.id) ready
            from director_scene_release e join ai_engineering_run r on r.id=e.run_id and r.commit_sha=e.commit_sha where e.run_id=:run and e.actor_id=:actor and r.actor_id=e.actor_id
            order by e.created_at desc,e.id desc limit 1
            """).param("run",run).param("actor",actor).query((r,n)->{
                Map<String,Object> result=new LinkedHashMap<>();
                result.put("id",r.getObject(1));result.put("commitSha",r.getString(2));result.put("state",r.getString(3));
                result.put("deploymentId",r.getObject(4));result.put("diagnostics",r.getString(5));result.put("ready",r.getBoolean(6));result.put("enabled",enabled&&railway.available());return result;
            }).optional().orElseGet(()->Map.of("state","AWAITING_APPROVAL","ready",false,"enabled",enabled&&railway.available(),"planCandidate",declarativeCandidate(run,actor)));
    }
    private boolean declarativeCandidate(UUID run,String actor){
        try{
            var d=draft(run,actor);
            if(!dynamicPilot(d)||d.candidate()==null||!ControlFixture.sha(d.candidate()).equals(d.digest()))return false;
            var changes=ControlAutonomousPolicy.JSON.readValue(d.candidate(),ControlAutonomousPolicy.Change[].class);
            var visual=Arrays.stream(changes).filter(c->DynamicSceneOverlay.VISUAL.equals(c.path())).findFirst().orElseThrow();
            ScenePlanPolicy.requireSource(visual.content());
            return true;
        }catch(Exception invalid){return false;}
    }
    enum AdmissionStage { CONSENT_AUDIT, DRAFT_CURRENT, COMMIT_IDENTITY, GITHUB_SOURCE, WORKER_PREFLIGHT, PRODUCTION_BUSY, PRODUCTION_EVIDENCE_UNAVAILABLE, ALREADY_ATTEMPTED, DYNAMIC_RUNTIME_NOT_READY, DYNAMIC_CANDIDATE_SCOPE }
    static final class AdmissionRejected extends ResponseStatusException {
        private final AdmissionStage stage;
        AdmissionRejected(AdmissionStage stage){super(HttpStatus.CONFLICT,"Reviewed scene release admission rejected.");this.stage=stage;}
        String code(){return "RELEASE_"+stage.name();}
    }
    static <T> T admission(AdmissionStage stage,java.util.function.Supplier<T> action){
        try{return action.get();}
        catch(AdmissionRejected ex){throw ex;}
        catch(RuntimeException ex){throw new AdmissionRejected(stage);}
    }
    static void admit(AdmissionStage stage,boolean condition){
        if(!condition)throw new AdmissionRejected(stage);
    }
    private record Prepared(Draft draft,ControlRailwayProduction.Live live){}
    private Prepared prepare(UUID run,String commit,String actor){
        var d=admission(AdmissionStage.DRAFT_CURRENT,()->draft(run,actor));
        admit(AdmissionStage.COMMIT_IDENTITY,commit.equals(d.commit()));
        admission(AdmissionStage.GITHUB_SOURCE,()->{verify(d);return true;});
        var live=admission(AdmissionStage.WORKER_PREFLIGHT,railway::workerPreflight);
        requireIdle(commit,live);
        return new Prepared(d,live);
    }
    private void requireIdle(String commit,ControlRailwayProduction.Live live){
        boolean idle=!admission(AdmissionStage.PRODUCTION_EVIDENCE_UNAVAILABLE,()->busy(jdbc));
        if(!idle)logBlockers();
        admit(AdmissionStage.PRODUCTION_BUSY,idle);
        admit(AdmissionStage.ALREADY_ATTEMPTED,!admission(AdmissionStage.ALREADY_ATTEMPTED,()->jdbc.sql(
            "select exists(select 1 from director_scene_release where commit_sha=:sha and (state in ('BUILD_FAILED','DEPLOY_FAILED') or deployment_id::text=:live))")
            .param("sha",commit).param("live",live.id()).query(Boolean.class).single()));
    }
    /** Explicit read-only preflight. Does not issue consent, create a release or dispatch a build. */
    public Map<String,Object> preflight(UUID run,String commit){
        String actor=DirectorIdentity.requireDirector().auditName();
        admit(AdmissionStage.CONSENT_AUDIT,enabled&&railway.available());
        admit(AdmissionStage.COMMIT_IDENTITY,ReviewedSceneSourcePin.sha(commit));
        var prepared=prepare(run,commit,actor);
        if(dynamicPilot(prepared.draft())){
            dynamicOverlay(prepared);
            return Map.of("admissionReady",true,"commitSha",commit,"requiresBuildConsent",false,"mode","DYNAMIC","runtimeCommit",prepared.live().commit());
        }
        return Map.of("admissionReady",true,"commitSha",commit,"requiresBuildConsent",true);
    }
    boolean dynamicPilot(Draft d){
        return dynamicEnabled&&jdbc.sql("""
            select exists(select 1 from director_scene_release_input i join episode_package_shot sh on sh.id=i.shot_id
              join episode_package_import p on p.id=sh.package_id
              where i.revision_id=:revision and i.run_id=:run and i.actor_id=:actor
                and p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid and p.episode_key='EP0072' and sh.shot_key='SHOT04')
            """).param("revision",d.revision()).param("run",d.run()).param("actor",d.actor()).query(Boolean.class).single();
    }
    private boolean compatibleRuntime(String workerCommit){
        if(!ReviewedSceneSourcePin.sha(runningCommit)||!ReviewedSceneSourcePin.sha(workerCommit))return false;
        if(runningCommit.equals(workerCommit))return true;
        // One owner-reviewed Backend-only child of V176; no wildcard runtime acceptance.
        if(!RenderQueueRecovery.V176.equals(workerCommit))return false;
        if(!"143162c232c3510349354d3de6e4dd804b04b1f3".equals(runningCommit)){
            if(!"84f8b5930c3761764b2c521552a881f153975633".equals(runningCommit)){
                if(!"a6116cee9cb7851d787da23b7173249007a4b874".equals(runningCommit))github.requireRecoveryParent(runningCommit,"a6116cee9cb7851d787da23b7173249007a4b874");
                github.requireRecoveryParent("a6116cee9cb7851d787da23b7173249007a4b874","84f8b5930c3761764b2c521552a881f153975633");
            }
            github.requireRecoveryParent("84f8b5930c3761764b2c521552a881f153975633","143162c232c3510349354d3de6e4dd804b04b1f3");
        }
        github.requireRecoveryParent("143162c232c3510349354d3de6e4dd804b04b1f3","4a83660a4e96cedf056cff93143110f83f8d2a72");
        github.requireRecoveryParent("4a83660a4e96cedf056cff93143110f83f8d2a72",workerCommit);
        return RenderQueueRecovery.backendOnly(github.immutableTree(workerCommit),github.immutableTree(runningCommit));
    }
    private boolean runtimeReady(ControlRailwayProduction.Live live){
        return compatibleRuntime(live.commit())&&jdbc.sql("""
            select exists(select 1 from episode_factory_worker_capability cap where cap.source_commit=:sha
              and cap.railway_deployment_id=:deployment and cap.build_checked and cap.reviewed_release_protocol
              and cap.dynamic_runtime_ready and cap.dynamic_runtime_reason='DECLARATIVE_RUNTIME_PROVEN'
              and cap.last_heartbeat_at>now()-interval '120 seconds' and cap.bundled_scenes @> '["EP0072-SHOT04"]'::jsonb)
            """).param("sha",live.commit()).param("deployment",live.id()).query(Boolean.class).single();
    }
    private String dynamicOverlay(Prepared prepared){
        admit(AdmissionStage.DYNAMIC_RUNTIME_NOT_READY,runtimeReady(prepared.live()));
        var d=prepared.draft();
        return admission(AdmissionStage.DYNAMIC_CANDIDATE_SCOPE,()->ControlAutonomousPolicy.json(DynamicSceneOverlay.prepare(
            github.immutableTree(d.root()),github.immutableTree(prepared.live().commit()),github.immutableTree(d.commit()),path->{
                var files=github.readSceneSources(d.commit(),List.of(path));
                if(files.size()!=1)throw denied("Incomplete visual overlay");
                return files.getFirst();
            })));
    }
    public Map<String,Object> approveDynamic(UUID run,String commit,UUID audit,boolean confirmed){
        String actor=DirectorIdentity.requireDirector().auditName();
        admit(AdmissionStage.CONSENT_AUDIT,enabled&&railway.available()&&dynamicEnabled&&confirmed&&audit!=null);
        admit(AdmissionStage.CONSENT_AUDIT,jdbc.sql("select exists(select 1 from ai_control_engineering_audit where id=:audit and actor_id=:actor)")
            .param("audit",audit).param("actor",actor).query(Boolean.class).single());
        admit(AdmissionStage.COMMIT_IDENTITY,ReviewedSceneSourcePin.sha(commit));
        var prepared=prepare(run,commit,actor);var d=prepared.draft();var live=prepared.live();
        admit(AdmissionStage.DYNAMIC_CANDIDATE_SCOPE,dynamicPilot(d));
        String overlay=dynamicOverlay(prepared),digest=ControlFixture.sha(overlay);
        tx.executeWithoutResult(t->{
            fence(jdbc);
            admit(AdmissionStage.DRAFT_CURRENT,d.equals(draft(run,actor)));
            requireIdle(commit,live);
            admit(AdmissionStage.DYNAMIC_RUNTIME_NOT_READY,runtimeReady(live));
            jdbc.sql("""
                insert into director_scene_release(id,revision_id,run_id,actor_id,audit_id,commit_sha,previous_deployment_id,previous_commit,state,
                    runtime_commit,runtime_deployment_id,dynamic_candidate_sha,dynamic_candidate_json)
                values(:id,:rev,:run,:actor,:audit,:commit,cast(:deployment as uuid),:runtime,'HEALTHY',
                    :runtime,cast(:deployment as uuid),:digest,:overlay)
                on conflict do nothing
                """).param("id",UUID.randomUUID()).param("rev",d.revision()).param("run",run).param("actor",actor)
                .param("audit",audit).param("commit",commit).param("deployment",live.id()).param("runtime",live.commit())
                .param("digest",digest).param("overlay",overlay).update();
        });
        return status(run);
    }
    // Recovery is separate from GET/preflight. It never dispatches, retries or creates a job.
    @Scheduled(initialDelayString="30000",fixedDelayString="60000")
    public void recoverObsoleteRenderQueue(){
        if(!enabled||!dynamicEnabled||!railway.available())return;
        try{
            if(!jdbc.sql("select exists(select 1 from remotion_render where status in ('QUEUED','RUNNING'))").query(Boolean.class).single())return;
            var live=railway.workerPreflight();
            if(!runtimeReady(live))return;
            for(String old:RenderQueueRecovery.pendingPins(jdbc)){
                String removed=RenderQueueRecovery.RETIRED.get(old);
                if(removed==null||old.equals(live.commit())||!railway.removedWorker(removed,old))continue;
                // Recheck the sole live deployment immediately before the short transaction.
                if(!live.equals(railway.workerPreflight()))return;
                var recovered=tx.execute(t->{fence(jdbc);return RenderQueueRecovery.retire(jdbc,old,live.commit(),live.id());});
                if(recovered!=null)for(var row:recovered)
                    LOG.info("MEDIAOS_RENDER_RECOVERED id={} previousStatus={} retiredSource={} deployment={}",row.id(),row.status(),old,removed);
            }
            if(!live.equals(railway.workerPreflight()))return;
            var legacy=tx.execute(t->{fence(jdbc);return RenderQueueRecovery.retireApprovedLegacy(jdbc,live.commit(),live.id());});
            if(legacy!=null)for(var row:legacy)
                LOG.info("MEDIAOS_RENDER_RECOVERED id={} previousStatus={} reason=DIRECTOR_CANCELLED_LEGACY",row.id(),row.status());
            RenderQueueRecovery.logRemaining(jdbc);
            logBlockers();
        }catch(RuntimeException ex){LOG.warn("MEDIAOS_RENDER_RECOVERY_EVIDENCE_UNAVAILABLE");}
    }
    // Read-only operational evidence; no retirement or cancellation of unidentified jobs.
    public Map<String,Object> productionBlockers(UUID run){
        String actor=DirectorIdentity.requireDirector().auditName();
        draft(run,actor);
        return blockerCounts();
    }
    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void reportProductionBlockers(){logBlockers();}
    private void logBlockers(){
        try{LOG.info("MEDIAOS_PRODUCTION_BLOCKERS {}",ControlAutonomousPolicy.json(blockerCounts()));}
        catch(RuntimeException ex){LOG.warn("MEDIAOS_PRODUCTION_BLOCKERS_UNAVAILABLE");}
    }
    private Map<String,Object> blockerCounts(){
        return Map.of("blockers",jdbc.sql("""
            select 'SCENE_RELEASE' kind,state,count(*) total from director_scene_release
                where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN') group by state
            union all select 'ENGINEERING_RELEASE',state,count(*) from ai_engineering_release
                where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN') group by state
            union all select 'RENDER',status,count(*) from remotion_render where status in ('QUEUED','RUNNING') group by status
            order by 1,2
            """).query((r,n)->Map.of("kind",r.getString(1),"state",r.getString(2),"count",r.getLong(3))).list());
    }
    public Map<String,Object> approve(UUID run,String commit,UUID audit,boolean confirmed){
        String actor=DirectorIdentity.requireDirector().auditName();

        admit(AdmissionStage.CONSENT_AUDIT,enabled&&railway.available()&&confirmed&&audit!=null);
        admit(AdmissionStage.CONSENT_AUDIT,admission(AdmissionStage.CONSENT_AUDIT,()->jdbc.sql(
                "select exists(select 1 from ai_control_engineering_audit where id=:audit and actor_id=:actor)")
                .param("audit",audit).param("actor",actor).query(Boolean.class).single()));
        admit(AdmissionStage.COMMIT_IDENTITY,ReviewedSceneSourcePin.sha(commit));
        var prepared=prepare(run,commit,actor);
        var d=prepared.draft();var live=prepared.live();
        admit(AdmissionStage.DYNAMIC_RUNTIME_NOT_READY,!dynamicPilot(d));
        tx.executeWithoutResult(t->{
            fence(jdbc);
            admit(AdmissionStage.DRAFT_CURRENT,d.equals(admission(AdmissionStage.DRAFT_CURRENT,()->draft(run,actor))));
            requireIdle(commit,live);
            jdbc.sql("""
                insert into director_scene_release(id,revision_id,run_id,actor_id,audit_id,commit_sha,previous_deployment_id,previous_commit,state)
                values(:id,:rev,:run,:actor,:audit,:commit,cast(:previous as uuid),:sha,'APPROVED')
                on conflict(audit_id) do nothing
                """).param("id",UUID.randomUUID()).param("rev",d.revision()).param("run",run).param("actor",actor)
                .param("audit",audit).param("commit",commit).param("previous",live.id()).param("sha",live.commit()).update();
        });
        return status(run);
    }
    static void fence(JdbcClient jdbc){jdbc.sql("select pg_advisory_xact_lock(172031)").query((r,n)->true).single();}
    static boolean busy(JdbcClient jdbc){
        return jdbc.sql("""
            select exists(select 1 from director_scene_release where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN'))
            or exists(select 1 from ai_engineering_release where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN'))
            or exists(select 1 from remotion_render where status in ('QUEUED','RUNNING'))
            """).query(Boolean.class).single();
    }
    record Intent(UUID id,UUID run,String actor,String commit,String previous,String previousCommit,String state,String deployment){}
    @Scheduled(fixedDelayString="30000")
    public void tick(){
        if(!enabled||!railway.available())return;
        jdbc.sql("""
            update director_scene_release set state='UNCERTAIN',checked_at=now()
            where (state='DISPATCHING' and checked_at<now()-interval '5 minutes')
              or (state='PENDING' and created_at<now()-interval '90 minutes')
            """).update();
        var work=jdbc.sql("""
            select id,run_id,actor_id,commit_sha,previous_deployment_id,previous_commit,state,deployment_id
            from director_scene_release where state in ('APPROVED','PENDING')
            order by created_at limit 1
            """).query((r,n)->new Intent(r.getObject(1,UUID.class),r.getObject(2,UUID.class),r.getString(3),r.getString(4),
                r.getString(5),r.getString(6),r.getString(7),r.getString(8))).optional().orElse(null);
        if(work==null)return;
        if("APPROVED".equals(work.state())){
            try{
                var d=draft(work.run(),work.actor());verify(d);var live=railway.workerPreflight();
                if(!work.commit().equals(d.commit())||!work.previous().equals(live.id())||!work.previousCommit().equals(live.commit()))
                    throw denied("Worker or reviewed source drifted.");
                if(!Boolean.TRUE.equals(tx.execute(t->{
                    fence(jdbc);
                    if(jdbc.sql("select exists(select 1 from remotion_render where status in ('QUEUED','RUNNING'))").query(Boolean.class).single())return false;
                    return transition(work,"APPROVED","DISPATCHING",null)==1;
                })))return;
            }catch(RuntimeException e){transition(work,"APPROVED","NOT_DISPATCHED",null);return;}
            try{
                String receipt=railway.dispatchWorker(work.commit());
                if(jdbc.sql("update director_scene_release set state='PENDING',deployment_id=cast(:receipt as uuid),checked_at=now() where id=:id and state='DISPATCHING'")
                        .param("id",work.id()).param("receipt",receipt).update()!=1)throw new IllegalStateException("Missing deployment receipt");
            }catch(RuntimeException e){transition(work,"DISPATCHING","UNCERTAIN",null);}
        }else{
            try{
                var d=draft(work.run(),work.actor());
                var candidate=SceneCodingPolicy.readCandidate(d.candidate(),github.immutableTree(d.base()));
                var result=railway.workerResult(work.deployment(),work.commit(),candidate);
                if("AWAITING_REVIEWED_CAPABILITY".equals(result.state())){
                    if(jdbc.sql("""
                        select exists(select 1 from episode_factory_worker_capability where source_commit=:sha and railway_deployment_id=:deployment
                         and reviewed_release_protocol and build_checked and last_heartbeat_at>now()-interval '120 seconds')
                        """).param("sha",work.commit()).param("deployment",work.deployment()).query(Boolean.class).single())
                        transition(work,"PENDING","HEALTHY",null);
                }else if(!"PENDING".equals(result.state()))transition(work,"PENDING",result.state(),result.diagnostics());
            }catch(RuntimeException failure){
                org.slf4j.LoggerFactory.getLogger(getClass()).warn("Scene release evidence unavailable id={}",work.id());
            }
        }
    }
    private int transition(Intent intent,String from,String to,String diagnostic){
        return jdbc.sql("update director_scene_release set state=:to,diagnostics=:diagnostic,checked_at=now() where id=:id and state=:from")
            .param("to",to).param("diagnostic",diagnostic,java.sql.Types.VARCHAR).param("id",intent.id()).param("from",from).update();
    }
}
