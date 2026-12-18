package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.system.PreviewAuthorizationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.*;

@Service
public class ControlExecutionService {
    private final ControlCenterService center;
    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    private final PreviewAuthorizationService approvals;
    private final boolean enabled;
    public record Spec(int lower,int upper){}
    public record Preview(UUID token,String expiresAt,String baseSha,String source,String testSource){}
    public record Job(UUID id,UUID taskId,String state,int lower,int upper,String baseSha,String source,String sourceSha,String testOutput,Integer compileExit,Integer testExit){}
    public record Lease(UUID id,UUID leaseId,int lower,int upper,String baseSha){}
    public record Result(UUID leaseId,String baseSha,String source,String sourceSha,int compileExit,int testExit,String testOutput){}
    private static final String COLUMNS="id,task_id,state,lower_bound,upper_bound,base_sha,source_text,source_sha,test_output,compile_exit,test_exit";
    public ControlExecutionService(ControlCenterService center,JdbcClient jdbc,PlatformTransactionManager tx,PreviewAuthorizationService approvals,
                                   @Value("${mediaos.control.code-worker.enabled:false}") boolean enabled){
        this.center=center;this.jdbc=jdbc;this.tx=new TransactionTemplate(tx);this.approvals=approvals;this.enabled=enabled;
    }
    public boolean enabled(){return enabled;}
    public Preview preview(UUID task,Spec spec){
        requireEnabled();String actor=center.actor(null);var t=center.task(null,actor,task);eligible(t);center.requireDependencies(null,actor,task);
        valid(spec);var auth=approvals.issue("CONTROL_CODE_FIXTURE",binding(task,spec));
        return new Preview(auth.token(),auth.expiresAt().toString(),ControlFixture.BASE_SHA,ControlFixture.source(spec.lower(),spec.upper()),ControlFixture.tests(spec.lower(),spec.upper()));
    }
    public Job queue(UUID task,Spec spec,String token,UUID audit){
        requireEnabled();String actor=center.actor(null);valid(spec);
        return tx.execute(status->{
            eligible(center.task(null,actor,task));center.requireDependencies(null,actor,task);
            if(audit==null||!jdbc.sql("select exists(select 1 from ai_control_engineering_audit where id=:audit and actor_id=:actor)").param("audit",audit).param("actor",actor).query(Boolean.class).single())throw denied("Engineering audit required.");
            approvals.consume(token,"CONTROL_CODE_FIXTURE",binding(task,spec));
            if(jdbc.sql("update ai_control_task set state='STARTED',updated_at=now() where id=:id and actor_id=:actor and domain='ENGINEERING' and state='QUEUED'")
                .param("id",task).param("actor",actor).update()!=1)throw denied("Task already started.");
            UUID id=UUID.randomUUID();
            jdbc.sql("insert into ai_control_execution(id,task_id,actor_id,state,lower_bound,upper_bound,base_sha,audit_id) values(:id,:task,:actor,'QUEUED',:lower,:upper,:sha,:audit)")
                .param("id",id).param("task",task).param("actor",actor).param("lower",spec.lower()).param("upper",spec.upper()).param("sha",ControlFixture.BASE_SHA).param("audit",audit).update();
            return get(id);
        });
    }
    public Optional<Job> job(UUID task){
        String actor=center.actor(null);center.task(null,actor,task);
        return jdbc.sql("select "+COLUMNS+" from ai_control_execution where task_id=:task and actor_id=:actor").param("task",task).param("actor",actor).query(ControlExecutionService::row).optional();
    }
    public Lease claim(String worker){
        requireEnabled();
        return tx.execute(status->{
            jdbc.sql("""
                with stale as (update ai_control_execution set state='UNKNOWN',completed_at=now() where state='RUNNING' and expires_at<=now() returning task_id)
                update ai_control_task set state='UNCERTAIN',updated_at=now() where id in (select task_id from stale) and state='STARTED'
                """).update();
            var job=jdbc.sql("select "+COLUMNS+" from ai_control_execution where state='QUEUED' order by created_at,id limit 1 for update skip locked").query(ControlExecutionService::row).optional().orElse(null);
            if(job==null)return null;
            UUID lease=UUID.randomUUID();
            if(jdbc.sql("update ai_control_execution set state='RUNNING',worker_id=:worker,lease_id=:lease,expires_at=now()+interval '10 minutes' where id=:id and state='QUEUED'")
                .param("worker",worker).param("lease",lease).param("id",job.id()).update()!=1)throw denied("Lease unavailable.");
            return new Lease(job.id(),lease,job.lower(),job.upper(),job.baseSha());
        });
    }
    public Job complete(String worker,UUID id,Result r){
        requireEnabled();
        if(r==null||r.leaseId()==null||r.source()==null||r.testOutput()==null||r.testOutput().length()>4000||r.compileExit()<0||r.compileExit()>255||r.testExit()<-1||r.testExit()>255)throw denied("Invalid worker evidence.");
        return tx.execute(status->{
            var locked=jdbc.sql("select "+COLUMNS+" from ai_control_execution where id=:id and worker_id=:worker and lease_id=:lease and state='RUNNING' and expires_at>now() for update")
                .param("id",id).param("worker",worker).param("lease",r.leaseId()).query(ControlExecutionService::row).optional().orElseThrow(()->denied("Worker lease is stale or mismatched."));
            String expected=ControlFixture.source(locked.lower(),locked.upper());
            if(!ControlFixture.BASE_SHA.equals(r.baseSha())||!expected.equals(r.source())||!ControlFixture.sha(expected).equals(r.sourceSha()))throw denied("Artifact or source pin mismatch.");
            boolean passed=r.compileExit()==0&&r.testExit()==0&&"PASS 5".equals(r.testOutput().trim());
            String state=passed?"PASSED":"FAILED";
            if(jdbc.sql("update ai_control_execution set state=:state,source_text=:source,source_sha=:sha,test_output=:output,compile_exit=:compile,test_exit=:test,completed_at=now() where id=:id and state='RUNNING'")
                .param("state",state).param("source",r.source()).param("sha",r.sourceSha()).param("output",r.testOutput()).param("compile",r.compileExit()).param("test",r.testExit()).param("id",id).update()!=1)throw denied("Lease lost.");
            if(jdbc.sql("update ai_control_task set state=:state,updated_at=now() where id=:task and state='STARTED' and domain='ENGINEERING'")
                .param("state",passed?"COMPLETE":"UNCERTAIN").param("task",locked.taskId()).update()!=1)throw denied("Task state changed.");
            jdbc.sql("insert into ai_control_message(id,task_id,role,content) values(:id,:task,'AGENT',:text)")
                .param("id",UUID.randomUUID()).param("task",locked.taskId()).param("text","Isolated Java fixture "+state+". SHA-256 "+r.sourceSha()+". No production changes.").update();
            return get(id);
        });
    }
    private Job get(UUID id){return jdbc.sql("select "+COLUMNS+" from ai_control_execution where id=:id").param("id",id).query(ControlExecutionService::row).single();}
    private static Job row(java.sql.ResultSet r,int n)throws java.sql.SQLException{return new Job(r.getObject(1,UUID.class),r.getObject(2,UUID.class),r.getString(3),r.getInt(4),r.getInt(5),r.getString(6),r.getString(7),r.getString(8),r.getString(9),r.getObject(10,Integer.class),r.getObject(11,Integer.class));}
    private static void eligible(ControlCenterService.Task t){if(!Set.of("development","java","test").contains(t.agent())||!"QUEUED".equals(t.state()))throw denied("Queued engineering Development, Java or Test task required.");}
    private static void valid(Spec s){if(s==null)throw denied("Fixture bounds required.");try{ControlFixture.source(s.lower(),s.upper());}catch(IllegalArgumentException e){throw denied("Invalid fixture bounds.");}}
    private static String binding(UUID task,Spec s){return task+"|"+ControlFixture.BASE_SHA+"|"+s.lower()+"|"+s.upper();}
    private void requireEnabled(){if(!enabled)throw denied("Isolated code worker not enabled.");}
    private static ResponseStatusException denied(String msg){return new ResponseStatusException(HttpStatus.CONFLICT,msg);}
}
