package com.architecturalthinking.mediaos.ai;

import com.architecturalthinking.mediaos.system.*;
import com.architecturalthinking.mediaos.workflow.EpisodeWorkspaceService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

class ToolLifecyclePostgresTest {
    @Test @EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:5432/media_os")
    void expiresReplayScrubsOnlyTransientDataAndFencesStrandedClaimsWithoutReleasingMoney() throws Exception {
        var ds=new PGSimpleDataSource();ds.setServerNames(new String[]{"127.0.0.1"});ds.setPortNumbers(new int[]{5432});
        ds.setDatabaseName("media_os");ds.setUser("media_os");ds.setPassword("media_os");
        String schema="tool_lifecycle_"+UUID.randomUUID().toString().replace("-","");
        try(var c=ds.getConnection();var s=c.createStatement()){s.execute("CREATE SCHEMA "+schema);}
        ds.setCurrentSchema(schema);
        var jwt=Jwt.withTokenValue("synthetic").header("alg","none").issuer("https://example.test").subject("director").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,List.of(new SimpleGrantedAuthority("ROLE_DIRECTOR"))));
        try {
            try(var c=ds.getConnection();var s=c.createStatement()){
                for(String f:List.of("V41__ai_spend_controls.sql","V42__exact_ai_usage.sql","V43__one_time_preview_authorizations.sql",
                    "V96__ai_preview_actor_binding.sql","V141__independent_ai_gateway_budget.sql","V142__ai_gateway_tool_replay.sql",
                    "V143__ai_gateway_tool_workflow.sql","V144__ai_tool_lifecycle.sql"))
                    s.execute(Files.readString(Path.of("src/main/resources/db/migration",f)));
            }
            UUID ep=UUID.randomUUID(),parent=UUID.randomUUID(),call=UUID.randomUUID(),other=UUID.randomUUID(),otherParent=UUID.randomUUID(),fresh=UUID.randomUUID();
            String actor=DirectorIdentity.requireDirector().auditName();
            var jdbc=JdbcClient.create(ds);
            var tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
            var previews=new PreviewAuthorizationService(jdbc);
            var workspace=mock(EpisodeWorkspaceService.class);
            when(workspace.episode(ep)).thenReturn(Map.of("episodeNumber","EP009","status","DRAFT"));
            var lifecycle=new ToolLifecycle(jdbc,tx,previews,workspace,ep);
            jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',1000),('PROVIDER','deepseek',1000),('TASK',:task,1000)")
                .param("task",ep+"/"+ToolWorkflow.TASK).update();
            String parentApproval=UUID.randomUUID().toString(),callApproval=UUID.randomUUID().toString();
            for(var id:List.of(parent,call,otherParent,fresh)) {
                jdbc.sql("insert into ai_gateway_reservation(id,principal_id,episode_id,task_id,approval_id,provider,held_micros,state) values(:id,:actor,:ep,:task,:approval,'deepseek',10,:state)")
                    .param("id",id).param("actor",actor).param("ep",id.equals(otherParent)?other.toString():ep.toString())
                    .param("task",ToolWorkflow.TASK).param("approval",id.equals(call)?callApproval:id.equals(parent)?parentApproval:UUID.randomUUID().toString())
                    .param("state",id.equals(call)?"RESERVED":"SETTLED").update();
            }
            for(var id:List.of(parent,otherParent,fresh)) {
                boolean old=!id.equals(fresh);
                jdbc.sql("""
                    insert into ai_gateway_tool_plan(parent_id,model,max_charge_micros,max_output_tokens,original_messages,assistant_payload,state,expires_at,continuation_call_id)
                    values(:id,'deepseek-v4-pro',100,40,'private prompt','private reasoning',:state,
                        now()+cast(:expiry as interval),:call)
                    """).param("id",id).param("state",id.equals(parent)?"CLAIMED":"READY")
                    .param("expiry",old?"-1 hours":"1 hours").param("call",id.equals(parent)?call:null).update();
                jdbc.sql("""
                    insert into ai_gateway_tool_replay(parent_id,principal_id,episode_id,task_id,payload,created_at,claimed_at,replay_approval_id)
                    values(:id,:actor,:ep,:task,'private replay',now()+cast(:age as interval),:claimed,:approval)
                    """).param("id",id).param("actor",actor).param("ep",id.equals(otherParent)?other.toString():ep.toString())
                    .param("task",ToolWorkflow.TASK).param("age",old?"-25 hours":"-1 hours")
                    .param("claimed",id.equals(parent)?java.time.OffsetDateTime.now().minusHours(25):null)
                    .param("approval",id.equals(parent)?UUID.fromString(callApproval):null).update();
            }
            jdbc.sql("insert into ai_gateway_draft_artifact(parent_id,call_id,title,content) values(:id,'keep','draft','preserve me')")
                .param("id",parent).update();
            assertThrows(RuntimeException.class,()->lifecycle.previewClose(other,parent,"incident-1"));
            assertThrows(RuntimeException.class,()->lifecycle.previewClose(ep,fresh,"incident-1"));
            var approval=lifecycle.previewClose(ep,parent,"incident-1");
            assertEquals(10,approval.snapshot().heldMicros());
            assertThrows(RuntimeException.class,()->lifecycle.closeStranded(ep,parent,"incident-2",approval.authorization().token().toString()));
            lifecycle.closeStranded(ep,parent,"incident-1",approval.authorization().token().toString());
            assertEquals("TERMINAL_UNCERTAIN",jdbc.sql("select state from ai_gateway_tool_plan where parent_id=:id").param("id",parent).query(String.class).single());
            assertEquals("UNCERTAIN",jdbc.sql("select state from ai_gateway_reservation where id=:id").param("id",call).query(String.class).single());
            assertEquals(10L,jdbc.sql("select held_micros from ai_gateway_reservation where id=:id").param("id",call).query(Long.class).single());
            assertThrows(RuntimeException.class,()->lifecycle.closeStranded(ep,parent,"incident-1",approval.authorization().token().toString()));
            assertEquals(1L,jdbc.sql("select count(*) from ai_gateway_tool_recovery").query(Long.class).single());
            lifecycle.scrubExpired();lifecycle.scrubExpired();
            assertEquals("{}",jdbc.sql("select assistant_payload from ai_gateway_tool_plan where parent_id=:id").param("id",parent).query(String.class).single());
            assertEquals("[]",jdbc.sql("select payload from ai_gateway_tool_replay where parent_id=:id").param("id",parent).query(String.class).single());
            assertEquals("preserve me",jdbc.sql("select content from ai_gateway_draft_artifact where parent_id=:id").param("id",parent).query(String.class).single());
            assertEquals("private reasoning",jdbc.sql("select assistant_payload from ai_gateway_tool_plan where parent_id=:id").param("id",otherParent).query(String.class).single());
            assertEquals("private reasoning",jdbc.sql("select assistant_payload from ai_gateway_tool_plan where parent_id=:id").param("id",fresh).query(String.class).single());
            // A stranded call with no reservation cannot acquire one after closure.
            UUID late=UUID.randomUUID();
            jdbc.sql("update ai_gateway_tool_plan set state='TERMINAL_UNCERTAIN',continuation_call_id=:late where parent_id=:id").param("late",late).param("id",fresh).update();
            assertFalse(new JdbcAiBudget(ds).reserve(late,new Scope(actor,ep.toString(),ToolWorkflow.TASK,UUID.randomUUID().toString()),"deepseek",10));
        } finally {
            SecurityContextHolder.clearContext();ds.setCurrentSchema("public");
            try(var c=ds.getConnection();var s=c.createStatement()){s.execute("DROP SCHEMA "+schema+" CASCADE");}
        }
    }
}
