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
@SpringBootTest(classes=ControlEngineeringHttpTest.App.class,webEnvironment=SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@TestPropertySource(properties={"spring.datasource.url=${CI_POSTGRES_URL}","spring.datasource.username=media_os","spring.datasource.password=media_os","spring.jpa.hibernate.ddl-auto=none","spring.session.jdbc.initialize-schema=never","mediaos.local-auth.enabled=true","mediaos.director-security.enabled=false","mediaos.google-auth.enabled=false","mediaos.ai.control-engineering.enabled=true","mediaos.ai.control-engineering.ongoing-enabled=true","mediaos.ai.control-engineering.single-trial-micros=310000"})
class ControlEngineeringHttpTest {
    static final AtomicInteger CALLS=new AtomicInteger();
    @Configuration @EnableAutoConfiguration(exclude={HibernateJpaAutoConfiguration.class,JpaRepositoriesAutoConfiguration.class})
    @Import({LocalDirectorSecurityConfiguration.class,GlobalCreationPreflightFilter.class,ControlCenterController.class,ControlCenterService.class,ControlOperationsController.class,ControlDelegationService.class,ControlExecutionService.class,ControlEngineeringController.class,ControlEngineeringService.class,ControlGitHubService.class,ControlGitHubController.class,PreviewAuthorizationService.class,AiRuntimePolicyService.class})
    static class App {
        @Bean UniversalAiGateway gateway(DataSource ds,AiRuntimePolicyService policy){
            var route=com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.routeFor("deepseek-flash","FAKE");
            var pro=com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.routeFor("deepseek-v4-pro","FAKE");
            var transport=ProviderAdapters.deepSeek((endpoint,key,body)->{
                int run=CALLS.incrementAndGet();
                String output=run==3?"{\"delegations\":[{\"agent\":\"Java\",\"instruction\":\"Wrong role key\"}]}":run==1?"{\"delegations\":[{\"agent\":\"java\",\"instruction\":\"Prepare an extension\"}]}":
                    "{\"baseCommit\":\""+ControlEngineeringService.BASE+"\",\"files\":[{\"path\":\"backend/src/main/java/com/architecturalthinking/mediaos/control/extension/Example.java\",\"content\":\"package com.architecturalthinking.mediaos.control.extension; public class Example {}\"}]}";
                return Map.of("id","fake-"+run,"choices",List.of(Map.of("finish_reason","stop","message",Map.of("content",output))),"usage",Map.of("prompt_tokens",10,"completion_tokens",5));
            });
            return new UniversalAiGateway(new RegistryMap(Map.of(com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.FLASH_ROUTE,route,com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.PRO_ROUTE,pro)),(q,r)->policy.engineeringPaidAiEnabled()&&ControlEngineeringService.permits(q,r),ref->Optional.of("synthetic"),new JdbcAiBudget(ds),(r,u)->3,Map.of(Protocol.CHAT_COMPLETIONS,transport),(r,q)->com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.cap(r.model(),q.maxOutputTokens()));
        }
        @Bean DirectorGatewayBridge bridge(UniversalAiGateway g,ObjectMapper m){return new DirectorGatewayBridge(g,m,"deepseek-v4-pro",true,100);}
    }
    @Autowired MockMvc mvc;@Autowired JdbcClient jdbc;@Autowired ObjectMapper mapper;
    @MockitoBean ProductionMemoryService memory;@MockitoBean EpisodeWorkspaceService workspace;
    final UUID actor=UUID.randomUUID();
    static final String BASE="/api/v1/control/development/tasks";
    private UsernamePasswordAuthenticationToken session(UUID actor,String role){return new UsernamePasswordAuthenticationToken(new LocalDirectorPrincipal(actor,"synthetic"),null,List.of(new SimpleGrantedAuthority(role)));}
    private MockHttpServletRequestBuilder write(String url,Object body)throws Exception{return post(url).with(authentication(session(actor,"ROLE_DIRECTOR"))).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));}
    private JsonNodeWrapper response(MockHttpServletRequestBuilder r)throws Exception{return new JsonNodeWrapper(mapper.readTree(mvc.perform(r).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()));}
    record JsonNodeWrapper(com.fasterxml.jackson.databind.JsonNode n){String token(){return n.get("token").asText();}}
    @Test void actualGatewayDevelopmentDelegationSpecialistProposalAndReview()throws Exception{
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',3000000),('PROVIDER','deepseek',3000000),('TASK','ENGINEERING/CONTROL_ENGINEERING',3000000) on conflict(kind,scope_key) do update set limit_micros=3000000").update();
        UUID parent=UUID.randomUUID();String root=BASE+"/"+parent;
        response(write(BASE,Map.of("agent","development","instruction","Prepare safe extension","requestId",parent)));
        var preview=response(write(root+"/model/preview",Map.of()));
        assertEquals("deepseek-flash",preview.n().get("model").asText());assertEquals(4096,preview.n().get("maxOutputTokens").asInt());assertEquals(304916,preview.n().get("maxChargeMicros").asLong());
        String token=preview.token();
        mvc.perform(write(root+"/model/start",Map.of("token",token))).andExpect(status().isPreconditionRequired());assertEquals(0,CALLS.get());
        mvc.perform(write(root+"/model/start",Map.of("token",token)).header(AiGatewayCostConsent.HEADER,"304916")).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("UNREVIEWED"));
        mvc.perform(write(root+"/model/start",Map.of("token",token)).header(AiGatewayCostConsent.HEADER,"304916")).andExpect(status().isConflict());
        String d=response(write(root+"/delegation/preview",Map.of("mode","MODEL_RESULT"))).token();
        String child=response(write(root+"/delegation/apply",Map.of("mode","MODEL_RESULT","token",d))).n().get(0).get("id").asText();
        String c=BASE+"/"+child;token=response(write(c+"/model/preview",Map.of())).token();
        mvc.perform(write(c+"/model/start",Map.of("token",token)).header(AiGatewayCostConsent.HEADER,"304916")).andExpect(status().isOk()).andExpect(jsonPath("$.baseCommit").value(ControlEngineeringService.BASE));
        assertEquals(2,CALLS.get());
        var review=response(write(c+"/review/preview",Map.of("decision","REVIEWED")));
        mvc.perform(write(c+"/review/apply",Map.of("token",review.token(),"decision","REJECTED"))).andExpect(status().isConflict());
        mvc.perform(write(c+"/review/apply",Map.of("token",review.token(),"decision","REVIEWED"))).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("REVIEWED"));
        mvc.perform(get(c+"/model").with(authentication(session(actor,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.draft.state").value("REVIEWED"));
        mvc.perform(get(c+"/model").with(authentication(session(UUID.randomUUID(),"ROLE_DIRECTOR")))).andExpect(status().isConflict());
        mvc.perform(get(c+"/model").with(authentication(session(actor,"ROLE_VIEWER")))).andExpect(status().isForbidden());
        mvc.perform(get(c+"/github").with(authentication(session(actor,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));
        mvc.perform(write(c+"/github/preview",Map.of())).andExpect(status().isConflict());
        mvc.perform(get(c+"/github").with(authentication(session(UUID.randomUUID(),"ROLE_DIRECTOR")))).andExpect(status().isConflict());
        mvc.perform(get(c+"/github").with(authentication(session(actor,"ROLE_VIEWER")))).andExpect(status().isForbidden());
        assertEquals(2L,jdbc.sql("select count(*) from ai_gateway_reservation where episode_id='ENGINEERING' and state='SETTLED' and principal_id=(select actor_id from ai_control_task where id=:parent)").param("parent",parent).query(Long.class).single());
        UUID rejected=UUID.randomUUID();String bad=BASE+"/"+rejected;
        response(write(BASE,Map.of("agent","development","instruction","Prepare another scoped extension","requestId",rejected)));
        String badToken=response(write(bad+"/model/preview",Map.of())).token();
        mvc.perform(write(bad+"/model/start",Map.of("token",badToken)).header(AiGatewayCostConsent.HEADER,"304916"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value("UNCERTAIN"));
        assertEquals("UNCERTAIN",jdbc.sql("select state from ai_control_task where id=:id").param("id",rejected).query(String.class).single());
        assertEquals(0L,jdbc.sql("select count(*) from ai_control_engineering_result where task_id=:id").param("id",rejected).query(Long.class).single());
        assertTrue(jdbc.sql("select content from ai_control_message where task_id=:id and role='AGENT'").param("id",rejected).query(String.class).single().contains("JSON schema"));
        assertEquals(1L,jdbc.sql("select count(*) from ai_call_ledger l join ai_gateway_reservation r on r.id=l.id where l.failure_message='ENGINEERING_SCHEMA_REJECTED' and l.status='FAILED' and r.principal_id=(select actor_id from ai_control_task where id=:parent)").param("parent",parent).query(Long.class).single());
        assertEquals(3L,jdbc.sql("select count(*) from ai_gateway_reservation where episode_id='ENGINEERING' and state='SETTLED' and principal_id=(select actor_id from ai_control_task where id=:parent)").param("parent",parent).query(Long.class).single());
        mvc.perform(write(bad+"/model/start",Map.of("token",badToken)).header(AiGatewayCostConsent.HEADER,"304916")).andExpect(status().isConflict());
        mvc.perform(write(bad+"/delegation/preview",Map.of("mode","MODEL_RESULT"))).andExpect(status().isConflict());
        assertEquals(3,CALLS.get());
        assertThrows(org.springframework.web.server.ResponseStatusException.class,()->ControlEngineeringService.validate("java","{\"baseCommit\":\""+ControlEngineeringService.BASE+"\",\"files\":[{\"path\":\"backend/src/main/resources/db/migration/V999__unsafe.sql\",\"content\":\"bad\"}]}"));
    }
}
