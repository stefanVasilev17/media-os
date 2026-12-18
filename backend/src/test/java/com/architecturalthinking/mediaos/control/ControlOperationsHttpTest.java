package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.system.*;
import com.architecturalthinking.mediaos.workflow.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:5432/media_os")
@SpringBootTest(classes=ControlOperationsHttpTest.App.class,webEnvironment=SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@TestPropertySource(properties={"spring.datasource.url=${CI_POSTGRES_URL}","spring.datasource.username=media_os","spring.datasource.password=media_os",
"spring.jpa.hibernate.ddl-auto=none","spring.session.jdbc.initialize-schema=never","mediaos.local-auth.enabled=true","mediaos.director-security.enabled=false","mediaos.google-auth.enabled=false",
"mediaos.worker-auth.enabled=true","mediaos.control.code-worker.enabled=true"})
class ControlOperationsHttpTest {
    @Configuration @EnableAutoConfiguration(exclude={HibernateJpaAutoConfiguration.class,JpaRepositoriesAutoConfiguration.class})
    @Import({LocalDirectorSecurityConfiguration.class,WorkloadSecurityConfiguration.class,WorkloadCredentialService.class,GlobalCreationPreflightFilter.class,
      ControlCenterController.class,ControlCenterService.class,ControlOperationsController.class,ControlDelegationService.class,ControlExecutionService.class,
      ControlCodeWorkerController.class,ControlProviderController.class,PreviewAuthorizationService.class})
    static class App {}
    @Autowired MockMvc mvc;@Autowired JdbcClient jdbc;@Autowired ObjectMapper mapper;@Autowired PlatformTransactionManager tx;
    @MockitoBean ProductionMemoryService memory;@MockitoBean EpisodeWorkspaceService workspace;
    @TempDir Path temp;
    final UUID actor=UUID.randomUUID();
    static final String BASE="/api/v1/control/development/tasks",WORKER="/api/v1/worker/control-code";
    private UsernamePasswordAuthenticationToken session(UUID actor,String role){return new UsernamePasswordAuthenticationToken(new LocalDirectorPrincipal(actor,"synthetic"),null,List.of(new SimpleGrantedAuthority(role)));}
    private MockHttpServletRequestBuilder write(String url,Object body)throws Exception{return post(url).with(authentication(session(actor,"ROLE_DIRECTOR"))).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));}
    private MockHttpServletRequestBuilder worker(String url,String token,Object body)throws Exception{return post(url).header("X-Worker-Id","offline-worker").header("X-MediaOS-Workload-Token",token).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));}
    private String response(MockHttpServletRequestBuilder r)throws Exception{return mvc.perform(r).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();}
    @Test void delegationAndRealJavaWorkerWithScopedLease()throws Exception{
        UUID parent=UUID.randomUUID();
        response(write(BASE,Map.of("agent","development","instruction","Create bounded clamp fixture","requestId",parent)));
        String d=BASE+"/"+parent+"/delegation/";
        var plan=mapper.readTree(response(write(d+"preview",Map.of("mode","LOCAL_RULES"))));
        assertEquals(3,plan.get("assignments").size());
        var children=mapper.readTree(response(write(d+"apply",Map.of("mode","LOCAL_RULES","token",plan.get("token").asText()))));
        assertEquals(3,children.size());
        mvc.perform(write(d+"apply",Map.of("mode","LOCAL_RULES","token",plan.get("token").asText()))).andExpect(status().isConflict());
        String javaTask=children.get(1).get("id").asText();assertEquals("java",children.get(1).get("agent").asText());
        String code=BASE+"/"+javaTask+"/code";
        var preview=mapper.readTree(response(write(code+"/preview",Map.of("lower",-9,"upper",21))));
        String token=preview.get("token").asText();
        mvc.perform(write(code+"/queue",Map.of("lower",-8,"upper",21,"token",token))).andExpect(status().isConflict());
        var job=mapper.readTree(response(write(code+"/queue",Map.of("lower",-9,"upper",21,"token",token))));
        assertEquals("QUEUED",job.get("state").asText());
        String good="a".repeat(43),wrong="b".repeat(43);
        new TransactionTemplate(tx).executeWithoutResult(s->{var admin=new WorkloadCredentialOfflineAdmin(jdbc);
            admin.issue("offline-worker","CONTROL_CODE",null,good,Duration.ofMinutes(10),"OFFLINE_TEST");
            admin.issue("offline-worker","VERIFICATION",null,wrong,Duration.ofMinutes(10),"OFFLINE_TEST");});
        mvc.perform(worker(WORKER+"/claim",wrong,Map.of())).andExpect(status().isUnauthorized());
        mvc.perform(post(WORKER+"/claim")).andExpect(status().isUnauthorized());
        var lease=mapper.readValue(response(worker(WORKER+"/claim",good,Map.of())),ControlExecutionService.Lease.class);
        assertEquals(job.get("id").asText(),lease.id().toString());
        var evidence=ControlJavaWorker.run(lease,temp);
        assertEquals(0,evidence.compileExit());assertEquals(0,evidence.testExit());assertEquals("PASS 5",evidence.testOutput().trim());
        String complete=WORKER+"/"+lease.id()+"/complete";
        var bad=new ControlExecutionService.Result(UUID.randomUUID(),evidence.baseSha(),evidence.source(),evidence.sourceSha(),0,0,"PASS 5");
        mvc.perform(worker(complete,good,bad)).andExpect(status().isConflict());
        var tampered=new ControlExecutionService.Result(evidence.leaseId(),evidence.baseSha(),"tampered",evidence.sourceSha(),0,0,"PASS 5");
        mvc.perform(worker(complete,good,tampered)).andExpect(status().isConflict());
        mvc.perform(worker(complete,good,evidence)).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("PASSED"));
        mvc.perform(worker(complete,good,evidence)).andExpect(status().isConflict());
        mvc.perform(worker(WORKER+"/claim",good,Map.of())).andExpect(status().isNoContent());
        mvc.perform(get(code).with(authentication(session(actor,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.job.sourceSha").value(evidence.sourceSha()));
        mvc.perform(get(code).with(authentication(session(UUID.randomUUID(),"ROLE_DIRECTOR")))).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/control/provider").with(authentication(session(actor,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.secretPresent").value(false)).andExpect(jsonPath("$.gatewayEnabled").value(false));
        mvc.perform(get("/api/v1/control/provider").with(authentication(session(actor,"ROLE_VIEWER")))).andExpect(status().isForbidden());
        String staleTask=children.get(2).get("id").asText();
        String staleCode=BASE+"/"+staleTask+"/code";
        var stalePreview=mapper.readTree(response(write(staleCode+"/preview",Map.of("lower",0,"upper",1))));
        var stale=mapper.readTree(response(write(staleCode+"/queue",Map.of("lower",0,"upper",1,"token",stalePreview.get("token").asText()))));
        var staleLease=mapper.readValue(response(worker(WORKER+"/claim",good,Map.of())),ControlExecutionService.Lease.class);
        jdbc.sql("update ai_control_execution set expires_at=now()-interval '1 minute' where id=:id").param("id",staleLease.id()).update();
        mvc.perform(worker(WORKER+"/claim",good,Map.of())).andExpect(status().isNoContent());
        mvc.perform(get(staleCode).with(authentication(session(actor,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.job.state").value("UNKNOWN"));
        assertEquals("UNCERTAIN",jdbc.sql("select state from ai_control_task where id=:id").param("id",UUID.fromString(staleTask)).query(String.class).single());

    }
}
