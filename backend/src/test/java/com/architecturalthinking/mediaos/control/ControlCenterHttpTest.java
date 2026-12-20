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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import javax.sql.DataSource;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:5432/media_os")
@SpringBootTest(classes=ControlCenterHttpTest.App.class,webEnvironment=SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@TestPropertySource(properties={"spring.datasource.url=${CI_POSTGRES_URL}","spring.datasource.username=media_os","spring.datasource.password=media_os",
"spring.jpa.hibernate.ddl-auto=none","spring.session.jdbc.initialize-schema=never","mediaos.local-auth.enabled=true","mediaos.director-security.enabled=false","mediaos.google-auth.enabled=false"})
class ControlCenterHttpTest {
    static final UUID EP=UUID.randomUUID(),OTHER=UUID.randomUUID(),ACTOR=UUID.randomUUID();
    static final AtomicInteger CALLS=new AtomicInteger();
    @Configuration @EnableAutoConfiguration(exclude={HibernateJpaAutoConfiguration.class,JpaRepositoriesAutoConfiguration.class})
    @Import({LocalDirectorSecurityConfiguration.class,GlobalCreationPreflightFilter.class,ControlCenterController.class,ControlCenterService.class,
      PreviewAuthorizationService.class,DurableToolReplay.class,AiRuntimePolicyService.class,ControlOperationsController.class,ControlDelegationService.class,ControlExecutionService.class,ControlKnowledgeController.class,ControlKnowledgeService.class})
    static class App {
        @Bean ToolWorkflow workflow(JdbcClient jdbc,PlatformTransactionManager tx,ObjectMapper mapper,PreviewAuthorizationService previews,
           DurableToolReplay journal,AiRuntimePolicyService policy,EpisodeWorkspaceService workspace,DataSource ds){
            var route=new Route("deepseek","deepseek-v4-pro",Protocol.CHAT_COMPLETIONS,"FAKE",Set.of(Capability.TEXT,Capability.TOOLS,Capability.THINKING),true,100);
            var transport=ProviderAdapters.deepSeek((endpoint,key,body)->{
                int n=CALLS.incrementAndGet();
                if(n==1)return Map.of("id","fake-1","choices",List.of(Map.of("finish_reason","tool_calls","message",
                  Map.of("content","","reasoning_content","private mock reasoning","tool_calls",List.of(Map.of("id","save","type","function","function",
                    Map.of("name","save_draft_artifact","arguments","{\"title\":\"draft\",\"content\":\"synthetic result\"}")))))),
                    "usage",Map.of("prompt_tokens",10,"completion_tokens",5));
                if(n>=3)return Map.of("id","fake-"+n,"choices",List.of(Map.of("finish_reason","stop","message",Map.of("content",n==3?"{\"delegations\":[{\"agent\":\"research\",\"instruction\":\"Check facts\"},{\"agent\":\"architect\",\"instruction\":\"Design scene\",\"dependsOn\":[\"research\"]}]}":"Specialist draft ready"))),"usage",Map.of("prompt_tokens",10,"completion_tokens",5));
                return Map.of("id","fake-2","choices",List.of(Map.of("finish_reason","stop","message",Map.of("content","Draft ready for review"))),
                    "usage",Map.of("prompt_tokens",16,"completion_tokens",4));
            });
            var gateway=new UniversalAiGateway(new RegistryMap(Map.of("tool-workflow",route)),(q,r)->true,ref->Optional.of("synthetic"),new JdbcAiBudget(ds),(r,u)->3,Map.of(Protocol.CHAT_COMPLETIONS,transport),(r,q)->10);
            return new ToolWorkflow(jdbc,new TransactionTemplate(tx),mapper,previews,journal,policy,workspace,gateway,EP,route.model(),100);
        }
    }
    @Autowired MockMvc mvc;@Autowired JdbcClient jdbc;@Autowired ObjectMapper mapper;
    @MockitoBean ProductionMemoryService memory;@MockitoBean EpisodeWorkspaceService workspace;
    @MockitoBean DirectorGatewayBridge bridge;
    private static UsernamePasswordAuthenticationToken session(UUID actor,String role){
        return new UsernamePasswordAuthenticationToken(new LocalDirectorPrincipal(actor,"synthetic"),null,List.of(new SimpleGrantedAuthority(role)));
    }
    private MockHttpServletRequestBuilder write(String url,Object body)throws Exception {
        return post(url).with(authentication(session(ACTOR,"ROLE_DIRECTOR"))).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));
    }
    private String base(UUID episode){return "/api/v1/episodes/"+episode+"/control";}
    @Test void queuedScopesAndActualMockGatewayToolFlowPersistAcrossReads()throws Exception{
        for(var e:List.of(EP,OTHER)){
            jdbc.sql("insert into episode(id,project_id,episode_number,title,current_stage,status) values(:id,:project,:number,'Synthetic','RESEARCH','DRAFT')")
                .param("id",e).param("project",ProductionOverviewService.PROJECT_ID).param("number",e.equals(EP)?"EP098":"EP099").update();
            when(workspace.episode(e)).thenReturn(Map.of("episodeNumber",e.equals(EP)?"EP098":"EP099","status","DRAFT"));
        }
        for(var e:List.of(EP,OTHER)){
            jdbc.sql("""
                insert into remotion_render(id,project_id,episode_id,composition_id,render_key,engine_version,input_props,render_hash,profile,status,width,height,fps,duration_in_frames,progress,error)
                values(:id,:project,:episode,:composition,'synthetic','test','{}'::jsonb,:hash,'FAST_PREVIEW','FAILED',640,360,30,30,20,'synthetic error not copied into model context')
                """).param("id",UUID.randomUUID()).param("project",ProductionOverviewService.PROJECT_ID).param("episode",e)
                .param("composition",e.equals(EP)?"M03-SELECTED":"M03-OTHER").param("hash",UUID.randomUUID().toString()).update();
        }
        String renderView=mvc.perform(get(base(EP)+"?agent=remotion").with(authentication(session(ACTOR,"ROLE_DIRECTOR"))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.renderEvidence.length()").value(1))
            .andExpect(jsonPath("$.renderEvidence[0].compositionId").value("M03-SELECTED"))
            .andExpect(jsonPath("$.renderEvidence[0].status").value("FAILED"))
            .andExpect(jsonPath("$.renderEvidence[0].errorPresent").value(true))
            .andReturn().getResponse().getContentAsString();
        assertFalse(renderView.contains("M03-OTHER"));assertFalse(renderView.contains("synthetic error not copied"));
        when(workspace.episode(ProductionOverviewService.EPISODE_ID)).thenReturn(Map.of("episodeNumber","EP001","status","DRAFT"));
        when(memory.preflight(anyString(),anyString(),any())).thenAnswer(i->{
            UUID audit=UUID.randomUUID(),ep=i.getArgument(2);
            jdbc.sql("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed,policy_version,approved_asset_count) values(:id,:ep,'ALL','TEST',1,'[]'::jsonb,true,'synthetic',1)")
                .param("id",audit).param("ep",ep).update();return Map.of("auditId",audit);
        });
        String base=base(EP),other=base(OTHER);
        UUID task=UUID.randomUUID();
        var body=Map.of("agent","object-engineer","instruction","Create synthetic draft","requestId",task);
        mvc.perform(post(base+"/tasks").with(authentication(session(ACTOR,"ROLE_DIRECTOR"))).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body))).andExpect(status().isForbidden());
        mvc.perform(post(base+"/tasks").with(authentication(session(ACTOR,"ROLE_VIEWER"))).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body))).andExpect(status().isForbidden());
        mvc.perform(write(base+"/tasks",body).header("X-MediaOS-Episode-Id",OTHER)).andExpect(status().isConflict());
        mvc.perform(write(base+"/tasks",body)).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("QUEUED"));
        mvc.perform(write(base+"/tasks",body)).andExpect(status().isOk());
        assertEquals(1L,jdbc.sql("select count(*) from ai_control_message where task_id=:id").param("id",task).query(Long.class).single());
        mvc.perform(get(other+"?agent=director&task="+task).with(authentication(session(ACTOR,"ROLE_DIRECTOR")))).andExpect(status().isConflict());
        mvc.perform(get(base+"?agent=director&task="+task).with(authentication(session(UUID.randomUUID(),"ROLE_DIRECTOR")))).andExpect(status().isConflict());
        mvc.perform(get(base(ProductionOverviewService.EPISODE_ID)).with(authentication(session(ACTOR,"ROLE_DIRECTOR")))).andExpect(status().isConflict());
        mvc.perform(write("/api/v1/control/development/tasks",Map.of("agent","java","instruction","Engineering only","requestId",UUID.randomUUID()))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/control/development").with(authentication(session(ACTOR,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.tasks[0].agent").value("java"));
        mvc.perform(get(base+"?agent=object-engineer&task="+task).with(authentication(session(ACTOR,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.providerConfigured").value(false)).andExpect(jsonPath("$.messages[0].content").value("Create synthetic draft"));
        String actions=base+"/tasks/"+task+"/actions/";
        mvc.perform(write(actions+"preview-start",Map.of())).andExpect(status().isConflict());assertEquals(0,CALLS.get());
        when(bridge.configured()).thenReturn(true);when(bridge.maxChargeMicros()).thenReturn(100L);
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',1000),('PROVIDER','deepseek',1000),('TASK',:task,1000) on conflict(kind,scope_key) do update set limit_micros=1000").param("task",EP+"/EPISODE_TOOL_WORKFLOW").update();
        String preview=mvc.perform(write(actions+"preview-start",Map.of())).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token=mapper.readTree(preview).get("token").asText();
        mvc.perform(write(actions+"start",Map.of("token",token))).andExpect(status().isPreconditionRequired());assertEquals(0,CALLS.get());
        mvc.perform(write(actions+"start",Map.of("token",token)).header(AiGatewayCostConsent.HEADER,"100")).andExpect(status().isOk());
        mvc.perform(write(actions+"start",Map.of("token",token)).header(AiGatewayCostConsent.HEADER,"100")).andExpect(status().isConflict());assertEquals(1,CALLS.get());
        preview=mvc.perform(write(actions+"preview-tool",Map.of("tool","save"))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        token=mapper.readTree(preview).get("token").asText();
        mvc.perform(write(actions+"execute-tool",Map.of("tool","save","token",token))).andExpect(status().isOk());
        preview=mvc.perform(write(actions+"preview-continue",Map.of())).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        token=mapper.readTree(preview).get("token").asText();
        mvc.perform(write(actions+"continue",Map.of("token",token)).header(AiGatewayCostConsent.HEADER,"100")).andExpect(status().isOk());
        String result=mvc.perform(get(base+"?agent=director&task="+task).with(authentication(session(ACTOR,"ROLE_DIRECTOR"))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.tasks[0].state").value("COMPLETE")).andExpect(jsonPath("$.artifacts[0].content").value("synthetic result")).andReturn().getResponse().getContentAsString();
        assertTrue(result.contains("Draft ready for review"));assertFalse(result.contains("private mock reasoning"));assertEquals(2,CALLS.get());
        UUID follow=UUID.randomUUID();
        var related=Map.of("agent","object-engineer","instruction","Refine the draft","requestId",follow,"parentTaskId",task);
        mvc.perform(write(other+"/tasks",related)).andExpect(status().isConflict());
        mvc.perform(write(base+"/tasks",related)).andExpect(status().isOk()).andExpect(jsonPath("$.parentTaskId").value(task.toString()));
        mvc.perform(get(base+"?agent=object-engineer&task="+follow).with(authentication(session(ACTOR,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.messages[0].content").value("Refine the draft"));
        UUID director=UUID.randomUUID();
        mvc.perform(write(base+"/tasks",Map.of("agent","director","instruction","Plan selected episode","requestId",director))).andExpect(status().isOk());
        start(base,director.toString());
        String d=base+"/tasks/"+director+"/delegation/";
        var proposal=mapper.readTree(mvc.perform(write(d+"preview",Map.of("mode","MODEL_RESULT"))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        var children=mapper.readTree(mvc.perform(write(d+"apply",Map.of("mode","MODEL_RESULT","token",proposal.get("token").asText()))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String research=children.get(0).get("id").asText(),architect=children.get(1).get("id").asText();
        mvc.perform(get(base+"?agent=director&task="+director).with(authentication(session(ACTOR,"ROLE_DIRECTOR"))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.delegatedTasks.length()").value(2))
            .andExpect(jsonPath("$.delegatedTasks[0].id").value(research)).andExpect(jsonPath("$.delegatedTasks[1].id").value(architect));

        mvc.perform(write(base+"/tasks/"+architect+"/actions/preview-start",Map.of())).andExpect(status().isConflict());
        start(base,research);start(base,architect);
        mvc.perform(get(base+"?agent=architect&task="+architect).with(authentication(session(ACTOR,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.prerequisites[0].state").value("COMPLETE")).andExpect(jsonPath("$.messages[1].content").value("Specialist draft ready"));
        assertEquals(5,CALLS.get());
        UUID videoDirector=UUID.randomUUID();
        mvc.perform(write(base+"/tasks",Map.of("agent","director","instruction","Prepare a new architecture video","requestId",videoDirector))).andExpect(status().isOk());
        String videoDelegation=base+"/tasks/"+videoDirector+"/delegation/";
        var videoPlan=mapper.readTree(mvc.perform(write(videoDelegation+"preview",Map.of("mode","LOCAL_RULES"))).andExpect(status().isOk()).andExpect(jsonPath("$.assignments.length()").value(6)).andReturn().getResponse().getContentAsString());
        var videoChildren=mapper.readTree(mvc.perform(write(videoDelegation+"apply",Map.of("mode","LOCAL_RULES","token",videoPlan.get("token").asText()))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        mvc.perform(get(base+"?agent=director&task="+videoDirector).with(authentication(session(ACTOR,"ROLE_DIRECTOR"))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.delegatedTasks.length()").value(6))
            .andExpect(jsonPath("$.delegatedTasks[0].agent").value("research")).andExpect(jsonPath("$.delegatedTasks[5].agent").value("object-engineer"));
        mvc.perform(write(base+"/tasks/"+videoChildren.get(1).get("id").asText()+"/actions/preview-start",Map.of())).andExpect(status().isConflict());
        assertEquals(5,CALLS.get(),"Creating a dependency-ordered video plan must not dispatch AI calls");
        String knowledge=base+"/tasks/"+research+"/knowledge/";
        var k=mapper.readTree(mvc.perform(write(knowledge+"preview",Map.of("note","Always verify evidence before diagrams."))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        mvc.perform(write(knowledge+"promote",Map.of("note","Changed note","token",k.get("token").asText()))).andExpect(status().isConflict());
        mvc.perform(write(knowledge+"promote",Map.of("note","Always verify evidence before diagrams.","token",k.get("token").asText()))).andExpect(status().isOk());
        mvc.perform(get(other+"?agent=research").with(authentication(session(ACTOR,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.reviewedKnowledge[0]").value("Always verify evidence before diagrams.")).andExpect(jsonPath("$.tasks.length()").value(0));
        mvc.perform(get(other+"?agent=architect").with(authentication(session(ACTOR,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.reviewedKnowledge.length()").value(0));
        mvc.perform(get(other+"?agent=research").with(authentication(session(UUID.randomUUID(),"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.reviewedKnowledge.length()").value(0));
        mvc.perform(get("/api/v1/control/development?agent=java").with(authentication(session(ACTOR,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.reviewedKnowledge.length()").value(0));



    }
    private void start(String base,String task)throws Exception{
        String path=base+"/tasks/"+task+"/actions/";
        var p=mapper.readTree(mvc.perform(write(path+"preview-start",Map.of())).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        mvc.perform(write(path+"start",Map.of("token",p.get("token").asText())).header(AiGatewayCostConsent.HEADER,"100")).andExpect(status().isOk());
    }
}
