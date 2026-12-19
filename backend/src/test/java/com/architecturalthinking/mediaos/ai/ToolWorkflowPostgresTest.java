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
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

class ToolWorkflowPostgresTest {
    @Test @EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:(?:55483/postgres|5432/media_os)")
    void actualApprovedToolsAndPaidContinuationSurviveReopenAndNeverRetry() throws Exception {
        var ds=new PGSimpleDataSource();ds.setServerNames(new String[]{"127.0.0.1"});
        boolean standard=System.getenv("CI_POSTGRES_URL").endsWith(":5432/media_os");
        ds.setPortNumbers(new int[]{standard?5432:55483});ds.setDatabaseName(standard?"media_os":"postgres");ds.setUser("media_os");if(standard)ds.setPassword("media_os");
        String schema="tool_workflow_"+UUID.randomUUID().toString().replace("-","");
        try(var c=ds.getConnection();var s=c.createStatement()){s.execute("CREATE SCHEMA "+schema);}
        ds.setCurrentSchema(schema);
        var jwt=Jwt.withTokenValue("synthetic").header("alg","none").issuer("https://example.test").subject("director").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,List.of(new SimpleGrantedAuthority("ROLE_DIRECTOR"))));
        var request=new MockHttpServletRequest();request.addHeader(AiGatewayCostConsent.HEADER,"100");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            try(var c=ds.getConnection();var s=c.createStatement()){
                for(String f:List.of("V41__ai_spend_controls.sql","V42__exact_ai_usage.sql","V43__one_time_preview_authorizations.sql",
                    "V96__ai_preview_actor_binding.sql","V141__independent_ai_gateway_budget.sql","V142__ai_gateway_tool_replay.sql","V143__ai_gateway_tool_workflow.sql"))
                    s.execute(Files.readString(Path.of("src/main/resources/db/migration",f)));
                s.execute("update ai_runtime_policy set paid_ai_enabled=true where id=1");
            }
            UUID ep=UUID.randomUUID();
            var jdbc=JdbcClient.create(ds);
            jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',1000),('PROVIDER','deepseek',1000),('TASK',:task,1000)")
                .param("task",ep+"/"+ToolWorkflow.TASK).update();
            var tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
            var mapper=new ObjectMapper();
            var previews=new PreviewAuthorizationService(jdbc);
            var journal=new DurableToolReplay(jdbc,mapper,previews);
            var policy=new AiRuntimePolicyService(jdbc);
            var workspace=mock(EpisodeWorkspaceService.class);
            when(workspace.episode(ep)).thenReturn(Map.of("episodeNumber","EP009","status","DRAFT"));
            var route=new Route("deepseek","deepseek-v4-pro",Protocol.CHAT_COMPLETIONS,"FAKE_SECRET",Set.of(Capability.TEXT,Capability.TOOLS,Capability.THINKING),true,100);
            var attempts=new AtomicInteger();
            var transport=ProviderAdapters.deepSeek((endpoint,key,body)->{
                int n=attempts.incrementAndGet();
                assertEquals("synthetic",key);
                assertEquals("deepseek-v4-pro",body.get("model"));
                var messages=(List<?>)body.get("messages");
                if(n%2==1){
                    assertEquals(2,messages.size());
                    var toolCalls=List.of(
                        Map.of("id","read-1","type","function","function",Map.of("name","read_scope","arguments","{}")),
                        Map.of("id","save-1","type","function","function",Map.of("name","save_draft_artifact","arguments","{\"title\":\"draft\",\"content\":\"candidate\"}")));
                    return Map.of("id","fake-"+n,"choices",List.of(Map.of("finish_reason","tool_calls","message",
                        Map.of("content","","reasoning_content","synthetic reasoning","tool_calls",toolCalls))),
                        "usage",Map.of("prompt_tokens",10,"completion_tokens",5));
                }
                assertEquals("none",body.get("tool_choice"));
                assertEquals(5,messages.size());
                assertEquals("synthetic reasoning",((Map<?,?>)messages.get(2)).get("reasoning_content"));
                assertEquals("tool",((Map<?,?>)messages.get(3)).get("role"));
                assertTrue(messages.toString().contains("UNAPPROVED_DRAFT"));
                if(n==4)throw new java.io.IOException("simulated disconnect");
                return Map.of("id","fake-"+n,"choices",List.of(Map.of("finish_reason","stop","message",Map.of("content","Draft saved for review"))),
                    "usage",Map.of("prompt_tokens",20,"completion_tokens",4));
            });
            var gateway=new UniversalAiGateway(new RegistryMap(Map.of(ToolWorkflow.ROUTE,route)),
                (q,r)->policy.paidAiEnabled()&&ToolWorkflow.permits(q,r),ref->Optional.of("synthetic"),
                new JdbcAiBudget(ds),(r,u)->3,Map.of(Protocol.CHAT_COMPLETIONS,transport),(r,q)->10);
            var service=new ToolWorkflow(jdbc,tx,mapper,previews,journal,policy,workspace,gateway,ep,route.model(),100);
            assertThrows(Rejected.class,()->service.previewStart(UUID.randomUUID(),"test",40));
            var preview=service.previewStart(ep,"prepare synthetic draft",40);
            assertThrows(RuntimeException.class,()->service.start(ep,"different prompt",40,preview.token().toString()));
            assertEquals(0,attempts.get());
            var started=service.start(ep,"prepare synthetic draft",40,preview.token().toString());
            assertEquals("WAITING_TOOLS",started.status()); UUID parent=started.callId();
            assertEquals(2,service.pending(ep,parent).size());
            assertThrows(RuntimeException.class,()->service.executeTool(ep,parent,"save-1",UUID.randomUUID().toString()));
            assertEquals(0L,jdbc.sql("select count(*) from ai_gateway_draft_artifact").query(Long.class).single());
            var read=service.previewTool(ep,parent,"read-1"); var save=service.previewTool(ep,parent,"save-1");
            assertFalse(read.writesDraft());assertTrue(save.writesDraft());
            assertThrows(RuntimeException.class,()->service.executeTool(ep,parent,"save-1",read.token().toString()));
            service.executeTool(ep,parent,"read-1",read.token().toString());
            assertThrows(Rejected.class,()->service.previewContinuation(ep,parent));
            service.executeTool(ep,parent,"save-1",save.token().toString());
            assertThrows(Rejected.class,()->service.executeTool(ep,parent,"save-1",save.token().toString()));
            assertEquals(1L,jdbc.sql("select count(*) from ai_gateway_draft_artifact").query(Long.class).single());
            // Reinstantiate service and journal; all conversation and approvals are durable.
            var reopened=new ToolWorkflow(jdbc,tx,mapper,previews,new DurableToolReplay(jdbc,mapper,previews),policy,workspace,gateway,ep,route.model(),100);
            var continuation=reopened.previewContinuation(ep,parent);
            request.removeHeader(AiGatewayCostConsent.HEADER);request.addHeader(AiGatewayCostConsent.HEADER,"99");
            assertThrows(RuntimeException.class,()->reopened.continueOnce(ep,parent,continuation.token().toString()));
            assertEquals(1,attempts.get());
            request.removeHeader(AiGatewayCostConsent.HEADER);request.addHeader(AiGatewayCostConsent.HEADER,"100");
            var done=reopened.continueOnce(ep,parent,continuation.token().toString());
            assertEquals("Draft saved for review",done.text());assertEquals(2,attempts.get());
            assertThrows(Rejected.class,()->reopened.continueOnce(ep,parent,continuation.token().toString()));
            assertEquals("COMPLETE",jdbc.sql("select state from ai_gateway_tool_plan where parent_id=:id").param("id",parent).query(String.class).single());
            assertEquals(2L,jdbc.sql("select count(*) from ai_gateway_reservation where state='SETTLED'").query(Long.class).single());
            assertEquals(24,jdbc.sql("select total_tokens from ai_call_ledger where id=:id").param("id",done.callId()).query(Integer.class).single());
            // Second synthetic workflow: a provider disconnect after dispatch holds the budget and permanently fences replay.
            var second=service.start(ep,"another draft",40,service.previewStart(ep,"another draft",40).token().toString()).callId();
            for(var c:service.pending(ep,second))service.executeTool(ep,second,c.id(),service.previewTool(ep,second,c.id()).token().toString());
            var uncertain=service.previewContinuation(ep,second);
            assertThrows(Rejected.class,()->service.continueOnce(ep,second,uncertain.token().toString()));
            assertEquals("TERMINAL_UNCERTAIN",jdbc.sql("select state from ai_gateway_tool_plan where parent_id=:id").param("id",second).query(String.class).single());
            assertEquals(10L,jdbc.sql("select held_micros from ai_gateway_reservation where state='UNCERTAIN'").query(Long.class).single());
            assertThrows(Rejected.class,()->service.continueOnce(ep,second,uncertain.token().toString()));
            assertEquals(4,attempts.get());
        } finally {
            RequestContextHolder.resetRequestAttributes();SecurityContextHolder.clearContext();ds.setCurrentSchema("public");
            try(var c=ds.getConnection();var s=c.createStatement()){s.execute("DROP SCHEMA "+schema+" CASCADE");}
        }
    }
}
