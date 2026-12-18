package com.architecturalthinking.mediaos.control;
import com.architecturalthinking.mediaos.system.PreviewAuthorizationService;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.*;

@Service
public class ControlKnowledgeService {
    private static final String OP="CONTROL_REVIEWED_KNOWLEDGE";
    private final ControlCenterService center;
    private final JdbcClient jdbc;
    private final PreviewAuthorizationService approvals;
    private final TransactionTemplate tx;
    public record Note(UUID id,UUID sourceTaskId,String agent,String note){}
    public record Preview(UUID token,java.time.OffsetDateTime expiresAt,String note,String sha){}
    public ControlKnowledgeService(ControlCenterService center,JdbcClient jdbc,PreviewAuthorizationService approvals,PlatformTransactionManager tx){
        this.center=center;this.jdbc=jdbc;this.approvals=approvals;this.tx=new TransactionTemplate(tx);
    }
    private ControlCenterService.Task eligible(UUID ep,UUID id,String note,UUID audit){
        String actor=center.actor(ep);var task=center.task(ep,actor,id);
        if(!"COMPLETE".equals(task.state())||note==null||note.isBlank()||note.length()>1000||audit==null)throw denied("Completed task and bounded manually reviewed note required.");
        if(ep==null&&jdbc.sql("select exists(select 1 from ai_control_engineering_result where task_id=:id and state='REJECTED')").param("id",id).query(Boolean.class).single())throw denied("Rejected draft.");
        boolean passed=ep==null?jdbc.sql("select exists(select 1 from ai_control_engineering_audit where id=:audit and actor_id=:actor)").param("audit",audit).param("actor",actor).query(Boolean.class).single():
            jdbc.sql("select exists(select 1 from production_preflight_audit where id=:audit and episode_id=:ep and passed=true)").param("audit",audit).param("ep",ep).query(Boolean.class).single();
        if(!passed)throw denied("Audit required.");return task;
    }
    public Preview preview(UUID ep,UUID task,String note,UUID audit){
        eligible(ep,task,note,audit);String sha=ControlFixture.sha(note);var p=approvals.issue(OP,task+"|"+sha);return new Preview(p.token(),p.expiresAt(),note,sha);
    }
    public Note promote(UUID ep,UUID task,String note,String token,UUID audit){
        return tx.execute(s->{var t=eligible(ep,task,note,audit);String sha=ControlFixture.sha(note);String actor=center.actor(ep);
            approvals.consume(token,OP,task+"|"+sha);UUID id=UUID.randomUUID();
            if(jdbc.sql("insert into ai_control_knowledge(id,source_task_id,actor_id,domain,agent_key,note,note_sha,audit_id) values(:id,:task,:actor,:domain,:agent,:note,:sha,:audit) on conflict do nothing")
                .param("id",id).param("task",task).param("actor",actor).param("domain",ep==null?"ENGINEERING":"PRODUCTION").param("agent",t.agent()).param("note",note).param("sha",sha).param("audit",audit).update()!=1)throw denied("Already promoted.");
            return new Note(id,task,t.agent(),note);
        });
    }
    private static ResponseStatusException denied(String msg){return new ResponseStatusException(HttpStatus.CONFLICT,msg);}
}
