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
@TestPropertySource(properties={"spring.datasource.url=${CI_POSTGRES_URL}","spring.datasource.username=media_os","spring.datasource.password=media_os","spring.jpa.hibernate.ddl-auto=none","spring.session.jdbc.initialize-schema=never","mediaos.local-auth.enabled=true","mediaos.director-security.enabled=false","mediaos.google-auth.enabled=false","mediaos.ai.control-engineering.enabled=true"})
class ControlEngineeringHttpTest {
    static final AtomicInteger CALLS=new AtomicInteger();
    @Configuration @EnableAutoConfiguration(exclude={HibernateJpaAutoConfiguration.class,JpaRepositoriesAutoConfiguration.class})
    @Import({LocalDirectorSecurityConfiguration.class,GlobalCreationPreflightFilter.class,ControlCenterController.class,ControlCenterService.class,ControlOperationsController.class,ControlDelegationService.class,ControlExecutionService.class,ControlEngineeringController.class,ControlEngineeringService.class,ControlGitHubService.class,ControlGitHubController.class,PreviewAuthorizationService.class,AiRuntimePolicyService.class})
    static class App {
        @Bean UniversalAiGateway gateway(DataSource ds,AiRuntimePolicyService policy){
            var route=new Route("deepseek","deepseek-v4-pro",Protocol.CHAT_COMPLETIONS,"FAKE",Set.of(Capability.TEXT,Capability.JSON_OBJECT,Capability.THINKING),true,100);
            var transport=ProviderAdapters.deepSeek((endpoint,key,body)->{
                int run=CALLS.incrementAndGet();
                String output=run==1?"{\"delegations\":[{\"agent\":\"java\",\"instruction\":\"Prepare an extension\"}]}":
                    "{\"baseCommit\":\""+ControlEngineeringService.BASE+"\",\"files\":[{\"path\":\"backend/src/main/java/com/architecturalthinking/mediaos/control/extension/Example.java\",\"content\":\"package com.architecturalthinking.mediaos.control.extension; public class Example {}\"}]}";
                return Map.of("id","fake-"+run,"choices",List.of(Map.of("finish_reason","stop","message",Map.of("content",output))),"usage",Map.of("prompt_tokens",10,"completion_tokens",5));
            });
            return new UniversalAiGateway(new RegistryMap(Map.of(ControlEngineeringService.ROUTE,route)),(q,r)->policy.paidAiEnabled()&&ControlEngineeringService.permits(q,r),ref->Optional.of("synthetic"),new JdbcAiBudget(ds),(r,u)->3,Map.of(Protocol.CHAT_COMPLETIONS,transport),(r,q)->10);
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
        jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',1000),('PROVIDER','deepseek',1000),('TASK','ENGINEERING/CONTROL_ENGINEERING',1000) on conflict(kind,scope_key) do update set limit_micros=1000").update();
        UUID parent=UUID.randomUUID();String root=BASE+"/"+parent;
        response(write(BASE,Map.of("agent","development","instruction","Prepare safe extension","requestId",parent)));
        String token=response(write(root+"/model/preview",Map.of())).token();
        mvc.perform(write(root+"/model/start",Map.of("token",token))).andExpect(status().isPreconditionRequired());assertEquals(0,CALLS.get());
        mvc.perform(write(root+"/model/start",Map.of("token",token)).header(AiGatewayCostConsent.HEADER,"100")).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("UNREVIEWED"));
        mvc.perform(write(root+"/model/start",Map.of("token",token)).header(AiGatewayCostConsent.HEADER,"100")).andExpect(status().isConflict());
        String d=response(write(root+"/delegation/preview",Map.of("mode","MODEL_RESULT"))).token();
        String child=response(write(root+"/delegation/apply",Map.of("mode","MODEL_RESULT","token",d))).n().get(0).get("id").asText();
        String c=BASE+"/"+child;token=response(write(c+"/model/preview",Map.of())).token();
        mvc.perform(write(c+"/model/start",Map.of("token",token)).header(AiGatewayCostConsent.HEADER,"100")).andExpect(status().isOk()).andExpect(jsonPath("$.baseCommit").value(ControlEngineeringService.BASE));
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
        assertEquals(2L,jdbc.sql("select count(*) from ai_gateway_reservation where episode_id='ENGINEERING' and state='SETTLED'").query(Long.class).single());
        assertThrows(org.springframework.web.server.ResponseStatusException.class,()->ControlEngineeringService.validate("java","{\"baseCommit\":\""+ControlEngineeringService.BASE+"\",\"files\":[{\"path\":\"backend/src/main/resources/db/migration/V999__unsafe.sql\",\"content\":\"bad\"}]}"));
    }
}
