package com.architecturalthinking.mediaos.ai;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.system.PreviewAuthorizationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

/**
 * Internal journal for server-owned tool results, never an arbitrary command dispatcher.
 * A settled parent reservation and exact Director preview are mandatory.
 * A claimed continuation cannot be automatically replayed after an uncertain dispatch.
 */
@org.springframework.stereotype.Service
public class DurableToolReplay {
    private static final String OPERATION="AI_TOOL_REPLAY";
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final PreviewAuthorizationService previews;

    public DurableToolReplay(JdbcClient jdbc,ObjectMapper mapper,PreviewAuthorizationService previews) {
        this.jdbc=jdbc; this.mapper=mapper; this.previews=previews;
    }

    /** Package-private: only a trusted server workflow can stage tool outputs. */
    @Transactional
    void stage(UUID parent, Scope scope, Result assistant,List<Tool> allowed,List<ToolReplay.ToolResult> results) {
        requireActor(scope);
        if(assistant.tools().size()>8 || allowed.size()>8 || assistant.reasoning()==null || assistant.reasoning().length()>200_000)
            throw denied();
        var replay=ToolReplay.messages(assistant,assistant.reasoning(),allowed,results,mapper);
        String payload=encode(replay);
        if(payload.length()>1_000_000) throw denied();
        int updated=jdbc.sql("""
            insert into ai_gateway_tool_replay(parent_id,principal_id,episode_id,task_id,payload)
            select id,principal_id,episode_id,task_id,:payload from ai_gateway_reservation
            where id=:id and principal_id=:principal and episode_id=:episode and task_id=:task
            and approval_id=:approval and state='SETTLED'
            on conflict do nothing
            """).param("id",parent).param("principal",scope.principalId()).param("episode",scope.episodeId())
            .param("task",scope.taskId()).param("approval",scope.approvalId()).param("payload",payload).update();
        if(updated!=1) throw denied();
    }

    @Transactional
    public PreviewAuthorizationService.IssuedAuthorization preview(UUID parent, String episode,String task) {
        String actor=DirectorIdentity.requireDirector().auditName();
        String payload=read(parent,episode,task,actor);
        return previews.issue(OPERATION,bind(parent,episode,task,payload));
    }

    /** Atomically consumes preview and marks the durable journal claimed; no network or tool side effects. */
    @Transactional
    public String claim(UUID parent,String episode,String task,String token) {
        String actor=DirectorIdentity.requireDirector().auditName();
        String payload=read(parent,episode,task,actor);
        previews.consume(token,OPERATION,bind(parent,episode,task,payload));
        int updated=jdbc.sql("""
            update ai_gateway_tool_replay set claimed_at=now(), replay_approval_id=:approval
            where parent_id=:id and principal_id=:principal and episode_id=:episode and task_id=:task and claimed_at is null and created_at > now()-interval '24 hours' and payload <> '[]'
            """).param("approval",UUID.fromString(token.trim())).param("id",parent).param("principal",actor)
            .param("episode",episode).param("task",task).update();
        if(updated!=1) throw denied();
        return payload;
    }

    @Transactional
    PreviewAuthorizationService.IssuedAuthorization previewPaid(UUID parent,String episode,String task,String terms) {
        String actor=DirectorIdentity.requireDirector().auditName();
        return previews.issue("AI_TOOL_CONTINUATION",bind(parent,episode,task,read(parent,episode,task,actor))+"\n"+terms);
    }

    @Transactional
    String claimPaid(UUID parent,String episode,String task,String terms,String token) {
        String actor=DirectorIdentity.requireDirector().auditName();
        String payload=read(parent,episode,task,actor);
        previews.consume(token,"AI_TOOL_CONTINUATION",bind(parent,episode,task,payload)+"\n"+terms);
        int updated=jdbc.sql("""
            update ai_gateway_tool_replay set claimed_at=now(), replay_approval_id=:approval
            where parent_id=:id and principal_id=:principal and episode_id=:episode and task_id=:task and claimed_at is null and created_at > now()-interval '24 hours' and payload <> '[]'
            """).param("approval",UUID.fromString(token.trim())).param("id",parent).param("principal",actor)
            .param("episode",episode).param("task",task).update();
        if(updated!=1) throw denied();
        return payload;
    }

    private String read(UUID parent,String episode,String task,String actor) {
        return jdbc.sql("""
            select payload from ai_gateway_tool_replay
            where parent_id=:id and principal_id=:principal and episode_id=:episode and task_id=:task and claimed_at is null and created_at > now()-interval '24 hours' and payload <> '[]'
            """).param("id",parent).param("principal",actor).param("episode",episode).param("task",task)
            .query(String.class).optional().orElseThrow(DurableToolReplay::denied);
    }
    private static String bind(UUID id,String episode,String task,String payload) {
        return id+"\n"+episode+"\n"+task+"\n"+payload;
    }
    private static void requireActor(Scope scope) {
        if(!DirectorIdentity.requireDirector().auditName().equals(scope.principalId())) throw denied();
    }
    private String encode(Object value) {
        try{return mapper.writeValueAsString(value);}
        catch(com.fasterxml.jackson.core.JsonProcessingException e){throw denied();}
    }
    private static IllegalStateException denied(){return new IllegalStateException("TOOL_REPLAY_DENIED");}
}
