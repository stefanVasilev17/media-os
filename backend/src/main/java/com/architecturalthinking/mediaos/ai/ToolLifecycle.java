package com.architecturalthinking.mediaos.ai;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.system.PreviewAuthorizationService;
import com.architecturalthinking.mediaos.workflow.EpisodeWorkspaceService;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Objects;
import java.util.UUID;

/** Internal lifecycle only. No provider dispatch, budget release, or protected asset mutations. */
public final class ToolLifecycle {
    private static final String OPERATION="AI_TOOL_CLOSE_STRANDED";
    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    private final PreviewAuthorizationService previews;
    private final EpisodeWorkspaceService workspace;
    private final UUID episode;

    public ToolLifecycle(JdbcClient jdbc,TransactionTemplate tx,PreviewAuthorizationService previews,
                         EpisodeWorkspaceService workspace,UUID episode) {
        this.jdbc=jdbc; this.tx=tx; this.previews=previews; this.workspace=workspace;
        this.episode=Objects.requireNonNull(episode);
    }

    public record RecoverySnapshot(UUID parent,UUID call,String reservationState,long heldMicros,String evidenceRef) {}
    public record RecoveryPreview(PreviewAuthorizationService.IssuedAuthorization authorization,RecoverySnapshot snapshot) {}

    /** A reference to an operator incident record, not proof of no charge. */
    public RecoveryPreview previewClose(UUID selected,UUID parent,String evidenceRef) {
        String actor=actor(selected);
        var snapshot=snapshot(parent,actor,evidenceRef,false);
        return new RecoveryPreview(previews.issue(OPERATION,binding(snapshot)),snapshot);
    }

    /** Irreversibly fences the old continuation. No retry; reserved money remains held until signed billing evidence. */
    public void closeStranded(UUID selected,UUID parent,String evidenceRef,String token) {
        String actor=actor(selected);
        tx.executeWithoutResult(status->{
            jdbc.sql("select id from ai_gateway_budget_lock where id=1 for update").query(Integer.class).single();
            var snapshot=snapshot(parent,actor,evidenceRef,true);
            previews.consume(token,OPERATION,binding(snapshot));
            if("RESERVED".equals(snapshot.reservationState())) {
                if(jdbc.sql("update ai_gateway_reservation set state='UNCERTAIN' where id=:id and state='RESERVED' and held_micros=:held")
                    .param("id",snapshot.call()).param("held",snapshot.heldMicros()).update()!=1)throw denied();
            }
            if(jdbc.sql("update ai_gateway_tool_plan set state='TERMINAL_UNCERTAIN' where parent_id=:id and state='CLAIMED'")
                .param("id",parent).update()!=1)throw denied();
            jdbc.sql("""
                insert into ai_gateway_tool_recovery(parent_id,continuation_call_id,approval_id,actor_id,evidence_ref,prior_reservation_state,held_micros)
                values(:parent,:call,:approval,:actor,:evidence,:state,:held)
                """).param("parent",parent).param("call",snapshot.call()).param("approval",UUID.fromString(token.trim()))
                .param("actor",actor).param("evidence",evidenceRef).param("state",snapshot.reservationState()).param("held",snapshot.heldMicros()).update();
            jdbc.sql("""
                update ai_call_ledger set status='FAILED',completed_at=now(),failure_message='STRANDED_TOOL_CONTINUATION_CLOSED'
                where id=:id and status='STARTED'
                """).param("id",snapshot.call()).update();
        });
    }

    private RecoverySnapshot snapshot(UUID parent,String actor,String evidence,boolean lock) {
        if(evidence==null||!evidence.matches("[A-Za-z0-9._:/-]{1,160}"))throw denied();
        return jdbc.sql("""
            select p.continuation_call_id,coalesce(c.state,'NO_RESERVATION') as reservation_state,coalesce(c.held_micros,0) as held
            from ai_gateway_tool_plan p join ai_gateway_reservation r on r.id=p.parent_id
            join ai_gateway_tool_replay j on j.parent_id=p.parent_id
            left join ai_gateway_reservation c on c.id=p.continuation_call_id
            where p.parent_id=:parent and p.state='CLAIMED' and p.expires_at<=now() and p.continuation_call_id is not null
              and r.principal_id=:actor and r.episode_id=:episode and r.task_id=:task and r.state='SETTLED'
              and j.claimed_at is not null and j.claimed_at<=now()-interval '24 hours'
              and (c.id is null or (c.principal_id=r.principal_id and c.episode_id=r.episode_id and c.task_id=r.task_id and c.provider=r.provider))
            """+(lock?" for update of p":"")).param("parent",parent).param("actor",actor)
            .param("episode",episode.toString()).param("task",ToolWorkflow.TASK)
            .query((r,n)->new RecoverySnapshot(parent,r.getObject(1,UUID.class),r.getString(2),r.getLong(3),evidence))
            .optional().orElseThrow(ToolLifecycle::denied);
    }

    /** Default-off bean; bounded scrub every five minutes, not deletion of audit rows or approved data. */
    @Scheduled(fixedDelay=300000,initialDelay=300000)
    public void scrubExpired() {
        tx.executeWithoutResult(status->{
            jdbc.sql("""
                with batch as (
                    select p.parent_id from ai_gateway_tool_plan p join ai_gateway_reservation r on r.id=p.parent_id
                    where p.expires_at<=now() and p.redacted_at is null and r.episode_id=:episode and r.task_id=:task
                    order by p.expires_at limit 100 for update of p skip locked
                )
                update ai_gateway_tool_plan p set assistant_payload='{}',original_messages='[]',redacted_at=now()
                from batch where p.parent_id=batch.parent_id
                """).param("episode",episode.toString()).param("task",ToolWorkflow.TASK).update();
            jdbc.sql("""
                with batch as (
                    select j.parent_id from ai_gateway_tool_replay j left join ai_gateway_tool_plan p on p.parent_id=j.parent_id
                    where j.redacted_at is null and j.episode_id=:episode and j.task_id=:task
                      and (j.created_at<=now()-interval '24 hours' or p.expires_at<=now())
                    order by j.created_at limit 100 for update of j skip locked
                )
                update ai_gateway_tool_replay j set payload='[]',redacted_at=now() from batch where j.parent_id=batch.parent_id
                """).param("episode",episode.toString()).param("task",ToolWorkflow.TASK).update();
        });
    }
    private String actor(UUID selected) {
        String actor=DirectorIdentity.requireDirector().auditName();
        if(!episode.equals(selected))throw denied();
        var e=workspace.episode(episode);String number=String.valueOf(e.get("episodeNumber"));
        if(!number.matches("EP[0-9]{3}")||Integer.parseInt(number.substring(2))<9||!"DRAFT".equals(e.get("status")))throw denied();
        return actor;
    }
    private String binding(RecoverySnapshot s) {
        return episode+"|"+s.parent()+"|"+s.call()+"|"+s.reservationState()+"|"+s.heldMicros()+"|"+s.evidenceRef();
    }
    private static IllegalStateException denied(){return new IllegalStateException("TOOL_LIFECYCLE_DENIED");}
}
