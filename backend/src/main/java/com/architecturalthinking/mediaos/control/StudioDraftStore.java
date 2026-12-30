package com.architecturalthinking.mediaos.control;

import org.springframework.jdbc.core.simple.JdbcClient;
import java.util.*;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.*;

/** Immutable prior-run draft reads and owner-scoped checkpoints. Never dispatches a model or publishes. */
final class StudioDraftStore {
    private StudioDraftStore(){}
    static boolean save(JdbcClient jdbc,UUID run,String actor,String base,List<Change> changes){
        String payload=changes.isEmpty()?null:json(combine(changes));
        if(payload!=null&&ControlAutonomousService.containsCredential(payload))throw new IllegalArgumentException("Sensitive draft");
        return jdbc.sql("""
            update ai_engineering_run set candidate_json=:payload,candidate_sha=:digest,reviewed_sha=null,updated_at=now()
            where id=:run and actor_id=:actor and base_commit=:base and left(instruction,length(:prefix))=:prefix
              and state='RUNNING' and not publication_started and not cancel_requested and expires_at>now()
            """).param("payload",payload,java.sql.Types.VARCHAR)
            .param("digest",payload==null?null:ControlFixture.sha(payload),java.sql.Types.VARCHAR)
            .param("run",run).param("actor",actor).param("base",base).param("prefix",StudioAgent.PREFIX).update()==1;
    }
    private record Saved(String payload,String digest){}
    static List<Change> load(JdbcClient jdbc,UUID previous,String actor,String base){
        var saved=jdbc.sql("""
            select r.candidate_json,r.candidate_sha from ai_engineering_run r
            where r.id=:run and r.actor_id=:actor and r.base_commit=:base and left(r.instruction,length(:prefix))=:prefix
              and r.state in ('BLOCKED','CANCELLED') and not r.publication_started and r.reviewed_sha is null
              and r.candidate_json is not null and r.candidate_sha is not null
              and r.used_calls>0 and r.used_calls=(select count(*) from ai_engineering_step s where s.run_id=r.id)
              and not exists(
                select 1 from ai_engineering_step s left join ai_gateway_reservation b on b.id=s.call_id
                where s.run_id=r.id and (s.state<>'COMPLETE' or b.id is null or b.state<>'SETTLED'
                    or b.principal_id is distinct from r.actor_id or b.episode_id is distinct from 'ENGINEERING'
                    or b.task_id is distinct from 'CONTROL_ENGINEERING' or b.provider is distinct from 'deepseek'))
            """).param("run",previous).param("actor",actor).param("base",base).param("prefix",StudioAgent.PREFIX)
            .query((row,index)->new Saved(row.getString(1),row.getString(2))).optional()
            .orElseThrow(()->new IllegalArgumentException("No confirmed unpublished draft in this scope"));
        if(!ControlFixture.sha(saved.payload()).equals(saved.digest())||ControlAutonomousService.containsCredential(saved.payload()))
            throw new IllegalArgumentException("Invalid saved draft digest");
        return readCandidate(saved.payload());
    }
}
