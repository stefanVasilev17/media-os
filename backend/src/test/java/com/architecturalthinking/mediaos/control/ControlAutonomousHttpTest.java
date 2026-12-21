package com.architecturalthinking.mediaos.control;
import com.architecturalthinking.mediaos.ai.*;
import com.architecturalthinking.mediaos.system.*;
import com.architecturalthinking.mediaos.workflow.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import javax.sql.DataSource;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:5432/media_os")
@SpringBootTest(classes=ControlAutonomousHttpTest.App.class,webEnvironment=SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@TestPropertySource(properties={"spring.datasource.url=${CI_POSTGRES_URL}","spring.datasource.username=media_os","spring.datasource.password=media_os","spring.jpa.hibernate.ddl-auto=none","spring.session.jdbc.initialize-schema=never","mediaos.local-auth.enabled=true","mediaos.director-security.enabled=false","mediaos.google-auth.enabled=false","mediaos.ai.control-engineering.enabled=true","mediaos.ai.control-engineering.ongoing-enabled=true","mediaos.ai.control-engineering.single-trial-micros=310000","mediaos.ai.control-autonomous.enabled=true","mediaos.control.github.base-commit="+ControlEngineeringService.BASE})
class ControlAutonomousHttpTest {
    static final AtomicInteger CALLS=new AtomicInteger();
    static final String PATH="frontend/src/styles/controlCenter.css", ORIGINAL=".example { color: red; }";
    static final String BLOB=ControlGitHubScope.blobSha(ORIGINAL);
    @Configuration @EnableAutoConfiguration(exclude={HibernateJpaAutoConfiguration.class,JpaRepositoriesAutoConfiguration.class})
    @Import({LocalDirectorSecurityConfiguration.class,GlobalCreationPreflightFilter.class,ControlCenterController.class,ControlCenterService.class,ControlOperationsController.class,ControlDelegationService.class,ControlExecutionService.class,ControlEngineeringController.class,ControlAutonomousController.class,ControlAutonomousService.class,ControlGitHubController.class,PreviewAuthorizationService.class,AiRuntimePolicyService.class})
    static class App {
        @Bean UniversalAiGateway gateway(DataSource ds,AiRuntimePolicyService policy){
            var route=com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.routeFor("deepseek-flash","FAKE");
            var pro=com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.routeFor("deepseek-v4-pro","FAKE");
            var transport=ProviderAdapters.deepSeek((endpoint,key,body)->{
                int run=CALLS.incrementAndGet();
                String output=switch(run){
                    case 1->ControlAutonomousPolicy.json(Map.of("assignments",List.of(Map.of("role","frontend","instruction","Fix mobile width","paths",List.of(PATH),"dependsOn",List.of()))));
                    case 2->ControlAutonomousPolicy.json(Map.of("baseCommit",ControlEngineeringService.BASE,"files",List.of(Map.of("path",PATH,"content",".example { max-width: 100%; }"))));
                    case 3->"{\"approved\":true,\"summary\":\"Scoped mobile fix; test before release.\"}";
                    default->throw new AssertionError("Unexpected provider call");
                };
                return Map.of("id","fake-"+run,"choices",List.of(Map.of("finish_reason","stop","message",Map.of("content",output))),"usage",Map.of("prompt_tokens",10,"completion_tokens",5));
            });
            return new UniversalAiGateway(new RegistryMap(Map.of(com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.FLASH_ROUTE,route,com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.PRO_ROUTE,pro)),(q,r)->policy.engineeringPaidAiEnabled()&&ControlAutonomousService.permits(q,r),ref->Optional.of("synthetic"),new JdbcAiBudget(ds),(r,u)->3,Map.of(Protocol.CHAT_COMPLETIONS,transport),(r,q)->com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.cap(r.model(),q.maxOutputTokens()));
        }
        @Bean DirectorGatewayBridge bridge(UniversalAiGateway g,ObjectMapper m){return new DirectorGatewayBridge(g,m,"deepseek-v4-pro",true,100);}
    }
    @Autowired MockMvc mvc;@Autowired JdbcClient jdbc;@Autowired ObjectMapper mapper;
    @MockitoBean ControlGitHubService github;@MockitoBean ControlEngineeringService engineering; @Autowired ControlAutonomousService orchestration;
    @MockitoBean ProductionMemoryService memory;@MockitoBean EpisodeWorkspaceService workspace;
    final UUID actor=UUID.randomUUID();
    static final String BASE="/api/v1/control/development/runs";
    private UsernamePasswordAuthenticationToken session(UUID actor,String role){return new UsernamePasswordAuthenticationToken(new LocalDirectorPrincipal(actor,"synthetic"),null,List.of(new SimpleGrantedAuthority(role)));}
    private MockHttpServletRequestBuilder write(String url,Object body)throws Exception{return post(url).with(authentication(session(actor,"ROLE_DIRECTOR"))).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));}
    private JsonNodeWrapper response(MockHttpServletRequestBuilder r)throws Exception{return new JsonNodeWrapper(mapper.readTree(mvc.perform(r).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()));}
    record JsonNodeWrapper(com.fasterxml.jackson.databind.JsonNode n){String token(){return n.get("token").asText();}}
    @Test void boundedAuthorizationAndDurableDraft()throws Exception{
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);
        org.mockito.Mockito.when(github.available()).thenReturn(true);
        org.mockito.Mockito.when(github.pinnedTree(ControlEngineeringService.BASE)).thenReturn(Map.of(PATH,"100644:blob:"+BLOB));
        org.mockito.Mockito.when(github.readSources(ControlEngineeringService.BASE,List.of(PATH))).thenReturn(List.of(new ControlGitHubService.SourceFile(PATH,BLOB,ORIGINAL)));
        org.mockito.Mockito.when(github.publishAutonomous(org.mockito.ArgumentMatchers.any())).thenAnswer(inv->{
            UUID id=inv.getArgument(0);
            assertEquals(1L,jdbc.sql("select count(*) from ai_engineering_run where id=:id and candidate_sha=reviewed_sha and state='RUNNING'").param("id",id).query(Long.class).single());
            jdbc.sql("update ai_engineering_run set publication_started=true where id=:id").param("id",id).update();
            return new ControlGitHubService.AutomaticPublication(123,ControlEngineeringService.BASE,"mediaos/v54-run-"+id);
        });
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',12000000),('PROVIDER','deepseek',12000000),('TASK','ENGINEERING/CONTROL_ENGINEERING',12000000) on conflict(kind,scope_key) do update set limit_micros=12000000").update();
        UUID id=UUID.randomUUID();
        var input=new ControlAutonomousService.Input(id,"Fix mobile width",3,3000000);
        String token=response(write(BASE+"/preview",input)).token();
        var start=Map.of("task",input,"token",token);
        mvc.perform(write(BASE+"/start",start)).andExpect(status().isPreconditionRequired());
        var changed=new ControlAutonomousService.Input(id,"Changed instruction",3,3000000);
        mvc.perform(write(BASE+"/start",Map.of("task",changed,"token",token)).header(AiGatewayCostConsent.HEADER,"3000000")).andExpect(status().isConflict());
        mvc.perform(write(BASE+"/start",start).header(AiGatewayCostConsent.HEADER,"3000000")).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("QUEUED"));
        mvc.perform(write(BASE+"/start",start).header(AiGatewayCostConsent.HEADER,"3000000")).andExpect(status().isConflict());
        assertEquals(0,CALLS.get());
        mvc.perform(get(BASE+"/"+id).with(authentication(session(UUID.randomUUID(),"ROLE_DIRECTOR")))).andExpect(status().isConflict());
        mvc.perform(get(BASE+"/"+id).with(authentication(session(actor,"ROLE_VIEWER")))).andExpect(status().isForbidden());
        orchestration.runNext();
        mvc.perform(get(BASE+"/"+id).with(authentication(session(actor,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("READY")).andExpect(jsonPath("$.prNumber").value(123)).andExpect(jsonPath("$.usedCalls").value(3)).andExpect(jsonPath("$.steps.length()").value(3));
        assertEquals(3,CALLS.get());
        assertEquals(3L,jdbc.sql("select count(*) from ai_gateway_reservation where episode_id='ENGINEERING' and state='SETTLED' and principal_id=(select actor_id from ai_engineering_run where id=:run)").param("run",id).query(Long.class).single());
        orchestration.runNext();assertEquals(3,CALLS.get());
        UUID cancelled=UUID.randomUUID();
        var second=new ControlAutonomousService.Input(cancelled,"Cancel before dispatch",3,3000000);
        String secondToken=response(write(BASE+"/preview",second)).token();
        mvc.perform(write(BASE+"/start",Map.of("task",second,"token",secondToken)).header(AiGatewayCostConsent.HEADER,"3000000")).andExpect(status().isOk());
        mvc.perform(write(BASE+"/"+cancelled+"/cancel",Map.of())).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("CANCELLED"));
        orchestration.runNext();assertEquals(3,CALLS.get());
    }
    @Test void strictScopeAndDependencies(){
        var tree=Map.of(PATH,"100644:blob:"+BLOB);
        var a=new ControlAutonomousPolicy.Assignment("frontend","Fix",List.of(PATH),List.of());
        String change=ControlAutonomousPolicy.json(Map.of("baseCommit",ControlEngineeringService.BASE,"files",List.of(Map.of("path",PATH,"content","body { max-width:100%; }"))));
        assertEquals(1,ControlAutonomousPolicy.changes(change,a,ControlEngineeringService.BASE,tree,Map.of(PATH,BLOB)).size());
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.changes(change,a,ControlEngineeringService.BASE,tree,Map.of()));
        var plan=Map.of("assignments",List.of(Map.of("role","frontend","instruction","Fix","paths",List.of(PATH),"dependsOn",List.of("java"))));
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.plan(ControlAutonomousPolicy.json(plan),List.of(PATH),3));
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.verdict("{\"approved\":\"true\",\"summary\":\"bad\"}"));
    }
}
