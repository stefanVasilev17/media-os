package com.architecturalthinking.mediaos.control;

import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/** Durable one-shot deployment intents and read-only Railway evidence collection. */
@Service
class ControlProductionReleases {
    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    private final ControlRailwayProduction railway;
    private final ControlGitHubService github;
    ControlProductionReleases(JdbcClient jdbc,PlatformTransactionManager manager,ControlRailwayProduction railway,ControlGitHubService github){
        this.jdbc=jdbc;this.tx=new TransactionTemplate(manager);this.railway=railway;this.github=github;
    }
    private static ResponseStatusException denied(String msg){return new ResponseStatusException(HttpStatus.CONFLICT,msg);}
    void approve(ControlAutonomousService.Run run,String actor,UUID audit,String previous){
        try{tx.executeWithoutResult(s->{
            ReviewedSceneReleaseService.fence(jdbc);
            if(jdbc.sql("select exists(select 1 from director_scene_release where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN'))").query(Boolean.class).single())throw denied("Worker release active.");
            var locked=jdbc.sql("""
                select id from ai_engineering_run where id=:id and actor_id=:actor and state='READY' and commit_sha=:sha
                  and production_target=:target and expires_at>now() and not cancel_requested for update
                """).param("id",run.id()).param("actor",actor).param("sha",run.commitSha()).param("target",railway.target()).query(UUID.class).optional();
            if(locked.isEmpty()||jdbc.sql("""
                update ai_engineering_release set state='APPROVED',audit_id=:audit,previous_deployment_id=cast(:live as uuid),checked_at=now()
                where run_id=:id and commit_sha=:sha and state='AWAITING_APPROVAL' and target=:target
                  and not exists(select 1 from ai_engineering_run where state='UNCERTAIN' and production_target is not null)
                """).param("id",run.id()).param("sha",run.commitSha()).param("target",railway.target()).param("audit",audit).param("live",previous).update()!=1)
                throw denied("Candidate is no longer eligible for deployment.");
        });}catch(DataIntegrityViolationException conflict){throw denied("Another production deployment is active or needs reconciliation.");}
    }
    private record Deploy(UUID id,int round,String commit,String base,int pr,String branch,String previous){}
    void dispatchApproved(String base){
        var d=jdbc.sql("""
            select r.id,e.round,e.commit_sha,r.base_commit,e.pr_number,e.branch,e.previous_deployment_id
            from ai_engineering_release e join ai_engineering_run r on r.id=e.run_id
            where e.state='APPROVED' and e.target=:target and e.round=r.correction_round and r.base_commit=:base
              and not r.cancel_requested and r.expires_at>now()
            """).param("target",railway.target()).param("base",base)
            .query((r,i)->new Deploy(r.getObject(1,UUID.class),r.getInt(2),r.getString(3),r.getString(4),r.getInt(5),r.getString(6),r.getString(7))).optional().orElse(null);
        if(d==null)return;
        try{
            var live=railway.preflight(d.base());
            if(!d.previous().equals(live.id()))throw denied("The live deployment changed after approval.");
            github.confirmProductionCandidate(d.pr(),d.commit(),d.branch(),d.base());
        }catch(RuntimeException failure){transition(d.id(),d.round(),"APPROVED","NOT_DISPATCHED",null);return;}
        // Once intent is claimed, no path returns to APPROVED, even after a process crash.
        if(!Boolean.TRUE.equals(tx.execute(s->{
            var locked=jdbc.sql("""
                select id from ai_engineering_run where id=:id and state='READY' and commit_sha=:sha
                    and not cancel_requested and expires_at>now() for update
                """).param("id",d.id()).param("sha",d.commit()).query(UUID.class).optional();
            return locked.isPresent()&&jdbc.sql("""
                update ai_engineering_release set state='DISPATCHING',checked_at=now(),dispatch_at=now()
                where run_id=:id and round=:round and commit_sha=:sha and state='APPROVED'
                """).param("id",d.id()).param("round",d.round()).param("sha",d.commit()).update()==1;
        })))return;
        try{
            String receipt=railway.dispatch(d.commit());
            if(jdbc.sql("""
                update ai_engineering_release set state='PENDING',deployment_id=cast(:receipt as uuid),checked_at=now()
                where run_id=:id and round=:round and commit_sha=:sha and state='DISPATCHING'
                """).param("id",d.id()).param("round",d.round()).param("sha",d.commit()).param("receipt",receipt).update()!=1)
                throw new IllegalStateException("Deployment receipt not recorded.");
        }catch(RuntimeException failure){transition(d.id(),d.round(),"DISPATCHING","UNCERTAIN",null);}
    }
    private int transition(UUID id,int round,String from,String to,String diagnostics){
        return jdbc.sql("""
            update ai_engineering_release set state=:to,checked_at=now(),diagnostics=:diagnostics
            where run_id=:id and round=:round and state=:from
            """).param("id",id).param("round",round).param("from",from).param("to",to).param("diagnostics",diagnostics,java.sql.Types.VARCHAR).update();
    }
    private record Poll(UUID id,int round,String receipt,String commit,String state){}
    void poll(){
        jdbc.sql("""
            update ai_engineering_release set state='UNCERTAIN',checked_at=now()
            where (state='DISPATCHING' and dispatch_at<now()-interval '5 minutes')
                or (state='PENDING' and dispatch_at<now()-interval '60 minutes')
            """).update();
        if(!railway.available())return;
        var p=jdbc.sql("""
            update ai_engineering_release e set checked_at=now() where (e.run_id,e.round)=(
                select run_id,round from ai_engineering_release where target=:target
                    and ((state='PENDING' and checked_at<now()-interval '20 seconds') or
                         (state='UNCERTAIN' and deployment_id is not null and checked_at<now()-interval '60 seconds'))
                    order by case when state='UNCERTAIN' then 1 else 0 end,checked_at limit 1 for update skip locked)
            returning e.run_id,e.round,e.deployment_id,e.commit_sha,e.state
            """).param("target",railway.target()).query((r,i)->new Poll(r.getObject(1,UUID.class),r.getInt(2),r.getString(3),r.getString(4),r.getString(5))).optional().orElse(null);
        if(p==null)return;
        try{
            var result=railway.result(p.receipt(),p.commit());
            if(java.util.Set.of("HEALTHY","BUILD_FAILED","DEPLOY_FAILED","UNCERTAIN").contains(result.state())&&!p.state().equals(result.state()))
                transition(p.id(),p.round(),p.state(),result.state(),result.diagnostics());
        }catch(RuntimeException failure){
            org.slf4j.LoggerFactory.getLogger(getClass()).warn("Production evidence unconfirmed run={} round={}",p.id(),p.round());
        }
    }
}
