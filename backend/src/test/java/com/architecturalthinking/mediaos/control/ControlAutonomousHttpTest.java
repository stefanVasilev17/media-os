package com.architecturalthinking.mediaos.control;
import com.architecturalthinking.mediaos.ai.*;
import com.architecturalthinking.mediaos.system.*;
import com.architecturalthinking.mediaos.workflow.*;
import com.fasterxml.jackson.databind.JsonNode;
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
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import javax.sql.DataSource;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.beans.factory.ObjectProvider;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:[0-9]+/task004_http")
@SpringBootTest(classes=ControlAutonomousHttpTest.App.class,webEnvironment=SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@TestPropertySource(properties={"spring.datasource.url=${CI_POSTGRES_URL}","spring.datasource.username=media_os","spring.datasource.password=media_os","spring.jpa.hibernate.ddl-auto=none","spring.session.jdbc.initialize-schema=never","mediaos.local-auth.enabled=true","mediaos.director-security.enabled=false","mediaos.google-auth.enabled=false","mediaos.ai.control-engineering.enabled=true","mediaos.ai.control-engineering.ongoing-enabled=true","mediaos.ai.control-engineering.single-trial-micros=310000","mediaos.ai.control-autonomous.enabled=true","mediaos.ai.control-autonomous.initial-delay-ms=3600000","mediaos.ai.control-autonomous.poll-ms=3600000","mediaos.ai.control-autonomous.heartbeat-ms=3600000","mediaos.control.github.base-commit="+ControlEngineeringService.BASE})
class ControlAutonomousHttpTest {
    static final AtomicInteger CALLS=new AtomicInteger();
    static final AtomicReference<String> STOP_AFTER_PREREQUISITE=new AtomicReference<>("");
    static final AtomicReference<Boolean> CONFLICT_CANDIDATE=new AtomicReference<>(false);
    static final java.util.concurrent.atomic.AtomicBoolean FENCE_AFTER_JAVA=new java.util.concurrent.atomic.AtomicBoolean(false);
    static final java.util.concurrent.atomic.AtomicBoolean BLOCK_FIRST_PROVIDER_CALL=new java.util.concurrent.atomic.AtomicBoolean(false);
    static final java.util.concurrent.atomic.AtomicBoolean FAIL_FIRST_PROVIDER_CALL=new java.util.concurrent.atomic.AtomicBoolean(false);
    static final AtomicInteger FAIL_PROVIDER_CALL_NUMBER=new AtomicInteger();
    static final java.util.concurrent.atomic.AtomicBoolean INTERRUPT_BEFORE_DEPENDENT_DISPATCH=new java.util.concurrent.atomic.AtomicBoolean(false);
    static volatile java.util.concurrent.CountDownLatch PROVIDER_ENTERED=new java.util.concurrent.CountDownLatch(0), RELEASE_PROVIDER=new java.util.concurrent.CountDownLatch(0);
    static final String PATH="frontend/src/styles/controlCenter.css", ORIGINAL=".example { color: red; }";
    static final String TEST_PATH="backend/src/test/java/com/architecturalthinking/mediaos/control/extension/ScopedTest.java", TEST_ORIGINAL="package com.architecturalthinking.mediaos.control.extension; class ScopedTest {}";
    static final String BEGIN="[DIRECTOR-BEGIN-005A]", MIDDLE="[DIRECTOR-MIDDLE-005A]", END="[DIRECTOR-END-005A]";
    static final String CONSTRAINTS="Acceptance constraints include authorization, path scope, cancellation, accounting, rate limits, production isolation, no deployment, and no release authority. ";
    static final String LARGE_OWNER_INSTRUCTION=BEGIN+"\nImplement the bounded Java helper and integrate its verified contract in the mobile UI.\n"
            +CONSTRAINTS.repeat(32)+"\n"+MIDDLE+"\nPreserve the literal note: \"café\\check\".\n"
            +CONSTRAINTS.repeat(33)+"\n"+END;
    static final Queue<String> OUTBOUND_BODIES=new java.util.concurrent.ConcurrentLinkedQueue<>();
    record ProviderAttribution(int sequence,String role,UUID runId,int stepSeq,UUID reservationId,String requestSha,boolean containsParentChildData){}
    static final Queue<ProviderAttribution> PROVIDER_ATTRIBUTION=new java.util.concurrent.ConcurrentLinkedQueue<>();
    static final String JAVA_PATH="backend/src/main/java/com/architecturalthinking/mediaos/control/extension/Scoped.java", JAVA_ORIGINAL="package com.architecturalthinking.mediaos.control.extension; class Scoped {}";
    static final String BLOB=ControlGitHubScope.blobSha(ORIGINAL), JAVA_BLOB=ControlGitHubScope.blobSha(JAVA_ORIGINAL);
    @Configuration @EnableScheduling @EnableAutoConfiguration(exclude={HibernateJpaAutoConfiguration.class,JpaRepositoriesAutoConfiguration.class})
    @Import({LocalDirectorSecurityConfiguration.class,GlobalCreationPreflightFilter.class,ControlCenterController.class,ControlCenterService.class,ControlOperationsController.class,ControlDelegationService.class,ControlExecutionService.class,ControlEngineeringController.class,ControlAutonomousController.class,ControlAutonomousService.class,ControlGitHubController.class,PreviewAuthorizationService.class,AiRuntimePolicyService.class})
    static class App {
        @Bean UniversalAiGateway gateway(DataSource ds,JdbcClient jdbc,AiRuntimePolicyService policy){
            var route=com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.routeFor("deepseek-flash","FAKE");
            var pro=com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.routeFor("deepseek-v4-pro","FAKE");
            var transport=ProviderAdapters.deepSeek((endpoint,key,body)->{
                int run=CALLS.incrementAndGet();
                String serializedBody=ControlAutonomousPolicy.json(body);
                OUTBOUND_BODIES.add(serializedBody);
                jdbc.sql("select r.id,s.seq,s.role,s.request_sha,b.id from ai_engineering_run r join ai_engineering_step s on s.run_id=r.id join ai_gateway_reservation b on b.id=s.call_id where b.state='RESERVED' and s.state='STARTED' order by b.created_at desc limit 1")
                        .query((row,index)->new ProviderAttribution(run,row.getString(3),UUID.fromString(row.getString(1)),row.getInt(2),UUID.fromString(row.getString(5)),row.getString(4),serializedBody.contains("synthetic parent-owned child")))
                        .optional().ifPresent(PROVIDER_ATTRIBUTION::add);
                if(run==1&&BLOCK_FIRST_PROVIDER_CALL.get()){PROVIDER_ENTERED.countDown();try{if(!RELEASE_PROVIDER.await(10,java.util.concurrent.TimeUnit.SECONDS))throw new AssertionError("Synthetic provider release timed out");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}}
                if((run==1&&FAIL_FIRST_PROVIDER_CALL.get())||run==FAIL_PROVIDER_CALL_NUMBER.get())throw new IllegalStateException("Synthetic ambiguous provider transport failure");
                String output=switch(run){
                    case 1->CONFLICT_CANDIDATE.get()
                            ?ControlAutonomousPolicy.json(Map.of("assignments",List.of(
                                Map.of("role","java","instruction","Propose helper tests","paths",List.of(TEST_PATH),"dependsOn",List.of()),
                                Map.of("role","test","instruction","Propose matching test","paths",List.of(TEST_PATH),"dependsOn",List.of("java")))))
                            :ControlAutonomousPolicy.json(Map.of("assignments",List.of(
                                Map.of("role","java","instruction","Add scoped helper","paths",List.of(JAVA_PATH),"dependsOn",List.of()),
                                Map.of("role","frontend","instruction","Use helper findings for UI","paths",List.of(PATH),"dependsOn",List.of("java")))));
                    case 2->{String path=CONFLICT_CANDIDATE.get()?TEST_PATH:JAVA_PATH;String content=CONFLICT_CANDIDATE.get()?"package com.architecturalthinking.mediaos.control.extension; class ScopedTest { static void verify(){} }":"package com.architecturalthinking.mediaos.control.extension; class Scoped { static String value(){ return \"ok\"; } }";if(FENCE_AFTER_JAVA.getAndSet(false))jdbc.sql("update ai_engineering_run set worker_token=:replacement where state='RUNNING'").param("replacement",UUID.randomUUID()).update();yield ControlAutonomousPolicy.json(Map.of("baseCommit",ControlEngineeringService.BASE,"files",List.of(Map.of("path",path,"content",content)),"handoff","Helper exposes value() returning a bounded string."));}
                    case 3->{if(CONFLICT_CANDIDATE.get())yield ControlAutonomousPolicy.json(Map.of("baseCommit",ControlEngineeringService.BASE,"files",List.of(Map.of("path",TEST_PATH,"content","package com.architecturalthinking.mediaos.control.extension; class ScopedTest { static void verify(){} }")),"handoff","Java test proposal."));assertTrue(body.toString().contains("Helper exposes value() returning a bounded string."));yield ControlAutonomousPolicy.json(Map.of("baseCommit",ControlEngineeringService.BASE,"files",List.of(Map.of("path",PATH,"content",".example { max-width: 100%; }")),"handoff","CSS proposal uses the verified helper finding."));}
                    case 4->{if(CONFLICT_CANDIDATE.get())yield ControlAutonomousPolicy.json(Map.of("baseCommit",ControlEngineeringService.BASE,"files",List.of(Map.of("path",TEST_PATH,"content","package com.architecturalthinking.mediaos.control.extension; class ScopedTest { static void verifyAgain(){} }")),"handoff","Test proposal overlaps the Java assignment."));yield "{\"approved\":true,\"summary\":\"Scoped mobile fix; test before release.\",\"handoff\":\"Run focused frontend and backend tests before release.\"}";}
                    default->throw new AssertionError("Unexpected provider call");
                };
                return Map.of("id","fake-"+run,"choices",List.of(Map.of("finish_reason","stop","message",Map.of("content",output))),"usage",Map.of("prompt_tokens",10,"completion_tokens",5));
            });
            return new UniversalAiGateway(new RegistryMap(Map.of(com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.FLASH_ROUTE,route,com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.PRO_ROUTE,pro)),(q,r)->policy.engineeringPaidAiEnabled()&&ControlAutonomousService.permits(q,r),ref->Optional.of("synthetic"),new JdbcAiBudget(ds),(r,u)->3,Map.of(Protocol.CHAT_COMPLETIONS,transport),(r,q)->com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.cap(r.model(),q.maxOutputTokens()));
        }
        @Bean DirectorGatewayBridge bridge(UniversalAiGateway g,ObjectMapper m){return new DirectorGatewayBridge(g,m,"deepseek-v4-pro",true,100);}
    }
    @Autowired MockMvc mvc;@Autowired JdbcClient jdbc;@Autowired ObjectMapper mapper;@Autowired DataSource dataSource;
    @Autowired PlatformTransactionManager txManager; @Autowired PreviewAuthorizationService approvals; @Autowired AiRuntimePolicyService runtimePolicy;
    @Autowired ObjectProvider<UniversalAiGateway> gatewayProvider;
    @BeforeEach void isolateSyntheticRunLedger(){
        // V158 parent/child identities are immutable; retain those uniquely-IDed fixtures and clean only standalone ledger rows.
        jdbc.sql("delete from ai_engineering_plan").update();jdbc.sql("delete from ai_engineering_step where run_id in (select id from ai_engineering_run where parent_id is null)").update();jdbc.sql("delete from ai_engineering_run where parent_id is null").update();
        jdbc.sql("update ai_gateway_reservation set created_at=now()-interval '2 minutes'").update();
        CALLS.set(0);STOP_AFTER_PREREQUISITE.set("");CONFLICT_CANDIDATE.set(false);FENCE_AFTER_JAVA.set(false);BLOCK_FIRST_PROVIDER_CALL.set(false);FAIL_FIRST_PROVIDER_CALL.set(false);FAIL_PROVIDER_CALL_NUMBER.set(0);INTERRUPT_BEFORE_DEPENDENT_DISPATCH.set(false);PROVIDER_ENTERED=new java.util.concurrent.CountDownLatch(0);RELEASE_PROVIDER=new java.util.concurrent.CountDownLatch(0);OUTBOUND_BODIES.clear();PROVIDER_ATTRIBUTION.clear();
    }
    @AfterEach void removeSyntheticRunLedger(){jdbc.sql("delete from ai_engineering_plan").update();jdbc.sql("delete from ai_engineering_step where run_id in (select id from ai_engineering_run where parent_id is null)").update();jdbc.sql("delete from ai_engineering_run where parent_id is null").update();}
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
        org.mockito.Mockito.when(github.pinnedTree(ControlEngineeringService.BASE)).thenReturn(Map.of(PATH,"100644:blob:"+BLOB,JAVA_PATH,"100644:blob:"+JAVA_BLOB));
        org.mockito.Mockito.when(github.readSources(org.mockito.ArgumentMatchers.eq(ControlEngineeringService.BASE),org.mockito.ArgumentMatchers.anyList())).thenAnswer(inv->{
            List<String> paths=inv.getArgument(1);var files=new ArrayList<ControlGitHubService.SourceFile>();
            if(paths.contains(PATH))files.add(new ControlGitHubService.SourceFile(PATH,BLOB,ORIGINAL));
            if(paths.contains(JAVA_PATH))files.add(new ControlGitHubService.SourceFile(JAVA_PATH,JAVA_BLOB,JAVA_ORIGINAL));
            return files;
        });
        org.mockito.Mockito.when(github.publishAutonomous(org.mockito.ArgumentMatchers.any())).thenAnswer(inv->{
            UUID id=inv.getArgument(0);
            assertEquals(1L,jdbc.sql("select count(*) from ai_engineering_run where id=:id and candidate_sha=reviewed_sha and state='RUNNING'").param("id",id).query(Long.class).single());
            jdbc.sql("update ai_engineering_run set publication_started=true where id=:id").param("id",id).update();
            return new ControlGitHubService.AutomaticPublication(123,ControlEngineeringService.BASE,"mediaos/v54-run-"+id);
        });
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',12000000),('PROVIDER','deepseek',12000000),('TASK','ENGINEERING/CONTROL_ENGINEERING',12000000) on conflict(kind,scope_key) do update set limit_micros=12000000").update();
        UUID id=UUID.randomUUID();
        CALLS.set(0);
        OUTBOUND_BODIES.clear();
        var input=new ControlAutonomousService.Input(id,LARGE_OWNER_INSTRUCTION,4,4000000);
        String token=response(write(BASE+"/preview",input)).token();
        var start=Map.of("task",input,"token",token);
        mvc.perform(write(BASE+"/start",start)).andExpect(status().isPreconditionRequired());
        var changed=new ControlAutonomousService.Input(id,"Changed instruction",4,4000000);
        mvc.perform(write(BASE+"/start",Map.of("task",changed,"token",token)).header(AiGatewayCostConsent.HEADER,"4000000")).andExpect(status().isConflict());
        mvc.perform(write(BASE+"/start",start).header(AiGatewayCostConsent.HEADER,"4000000")).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("QUEUED"));
        mvc.perform(write(BASE+"/start",start).header(AiGatewayCostConsent.HEADER,"4000000")).andExpect(status().isConflict());
        assertEquals(0,CALLS.get());
        mvc.perform(get(BASE+"/"+id).with(authentication(session(UUID.randomUUID(),"ROLE_DIRECTOR")))).andExpect(status().isConflict());
        mvc.perform(get(BASE+"/"+id).with(authentication(session(actor,"ROLE_VIEWER")))).andExpect(status().isForbidden());
        orchestration.runNext();
        var plannerMessages=new ArrayList<String>();
        String plannerPrefix="Decompose the complete owner instruction into ordered, independently verifiable slices";
        for(String body:OUTBOUND_BODIES){
            for(JsonNode message:mapper.readTree(body).path("messages")){
                if("user".equals(message.path("role").asText())&&message.path("content").isTextual()){
                    String content=message.path("content").textValue();
                    if(content.startsWith(plannerPrefix))plannerMessages.add(content);
                }
            }
        }
        assertEquals(1,plannerMessages.size(),"Exactly one outbound planner user message, identified by its prompt header");
        String planner=plannerMessages.getFirst(), delimiter="\nComplete owner instruction: ";
        int instructionStart=planner.indexOf(delimiter);
        assertTrue(instructionStart>=0,"Planner request must contain the instruction field");
        String decodedInstruction=planner.substring(instructionStart+delimiter.length());
        assertAll("Decoded outbound planner instruction",
                ()->assertTrue(decodedInstruction.startsWith(BEGIN),"Beginning marker missing"),
                ()->assertTrue(decodedInstruction.contains(MIDDLE),"Middle marker missing"),
                ()->assertTrue(decodedInstruction.endsWith(END),"Ending marker missing"),
                ()->assertEquals(input.instruction(),decodedInstruction,"Complete authorized instruction must reach the provider body"));
        mvc.perform(get(BASE+"/"+id).with(authentication(session(actor,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("READY")).andExpect(jsonPath("$.prNumber").value(123)).andExpect(jsonPath("$.usedCalls").value(4)).andExpect(jsonPath("$.steps.length()").value(4)).andExpect(jsonPath("$.steps[2].dependencies[0]").value("java")).andExpect(jsonPath("$.steps[2].handoff").value("CSS proposal uses the verified helper finding."))
                .andExpect(jsonPath("$.plan.length()").value(2)).andExpect(jsonPath("$.plan[1].dependsOn[0]").value("java"));
        assertEquals(4,CALLS.get());
        assertEquals(4L,jdbc.sql("select count(*) from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id and b.state='SETTLED'").param("id",id).query(Long.class).single());
        assertTrue(jdbc.sql("select committed_micros<=max_micros and used_calls<=max_calls from ai_engineering_run where id=:id").param("id",id).query(Boolean.class).single());
        assertEquals(2,jdbc.sql("select jsonb_array_length(candidate_json::jsonb) from ai_engineering_run where id=:id").param("id",id).query(Integer.class).single(),"Both implementation-stage edits must consolidate into one reviewed candidate");
        assertEquals(1L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and dependencies='[\"java\"]' and handoff is not null").param("id",id).query(Long.class).single());
        long settledBeforeResume=jdbc.sql("select count(*) from ai_gateway_reservation where state='SETTLED'").query(Long.class).single();
        ControlAutonomousService recreated=new ControlAutonomousService(jdbc,txManager,approvals,runtimePolicy,gatewayProvider,github,engineering,true,ControlEngineeringService.BASE);
        jdbc.sql("update ai_engineering_run set state='RUNNING',phase='AI_REVIEW',worker_token=:worker,publication_started=false,pr_number=null,commit_sha=null,branch=null,updated_at=now()-interval '6 minutes' where id=:id")
                .param("worker",UUID.randomUUID()).param("id",id).update();
        recreated.runNext();
        assertEquals(4,CALLS.get(),"Between-stage recovery by a recreated service must reuse every integrity-checked completed stage without provider redispatch");
        assertEquals(settledBeforeResume,jdbc.sql("select count(*) from ai_gateway_reservation where state='SETTLED'").query(Long.class).single(),"Recovery must not add reservations for completed prompts");
        assertEquals("READY",jdbc.sql("select state from ai_engineering_run where id=:id").param("id",id).query(String.class).single());
        String owner=jdbc.sql("select actor_id from ai_engineering_run where id=:id").param("id",id).query(String.class).single();
        String handoffContext="java: Helper exposes value() returning a bounded string.";
        String savedPlan=jdbc.sql("select plan_json from ai_engineering_plan where run_id=:id and plan_sha=:sha")
                .param("id",id).param("sha",ControlFixture.sha(jdbc.sql("select plan_json from ai_engineering_plan where run_id=:id").param("id",id).query(String.class).single()))
                .query(String.class).single();
        assertTrue(savedPlan.contains("Complete owner instruction")||savedPlan.contains("Use helper findings for UI"));
        assertEquals(input.instruction(),jdbc.sql("select instruction from ai_engineering_run where id=:id").param("id",id).query(String.class).single());
        assertEquals(ControlFixture.sha(input.instruction()),jdbc.sql("select instruction_sha from ai_engineering_plan where run_id=:id").param("id",id).query(String.class).single());
        assertEquals(2,recreated.loadPlan(id,ControlEngineeringService.BASE,input.instruction(),List.of(PATH,JAVA_PATH)).size());
        assertThrows(RuntimeException.class,()->recreated.loadPlan(id,ControlEngineeringService.BASE,input.instruction(),List.of(JAVA_PATH)));
        String planJson=jdbc.sql("select plan_json from ai_engineering_plan where run_id=:id").param("id",id).query(String.class).single();
        jdbc.sql("update ai_engineering_plan set plan_json='{}' where run_id=:id").param("id",id).update();
        assertThrows(IllegalStateException.class,()->recreated.loadPlan(id,ControlEngineeringService.BASE,input.instruction(),List.of(PATH,JAVA_PATH)));
        jdbc.sql("update ai_engineering_plan set plan_json=:plan where run_id=:id").param("plan",planJson).param("id",id).update();
        assertEquals(handoffContext,recreated.loadPrerequisiteContext(owner,id,List.of("java")));
        assertThrows(RuntimeException.class,()->recreated.loadPrerequisiteContext("other-actor",id,List.of("java")));
        assertThrows(RuntimeException.class,()->recreated.loadPrerequisiteContext(owner,UUID.randomUUID(),List.of("java")));
        String result=jdbc.sql("select result_json from ai_engineering_step where run_id=:id and role='java'").param("id",id).query(String.class).single();
        jdbc.sql("update ai_engineering_step set result_json=:bad where run_id=:id and role='java'").param("bad",result.replace("Helper exposes","Tampered content")).param("id",id).update();
        assertThrows(RuntimeException.class,()->recreated.loadPrerequisiteContext(owner,id,List.of("java")));
        jdbc.sql("update ai_engineering_step set result_json=:result where run_id=:id and role='java'").param("result",result).param("id",id).update();
        jdbc.sql("update ai_engineering_step set state='UNCERTAIN' where run_id=:id and role='java'").param("id",id).update();
        assertThrows(RuntimeException.class,()->recreated.loadPrerequisiteContext(owner,id,List.of("java")));
        jdbc.sql("update ai_engineering_step set state='COMPLETE' where run_id=:id and role='java'").param("id",id).update();
        String validHandoff=jdbc.sql("select handoff from ai_engineering_step where run_id=:id and role='java'").param("id",id).query(String.class).single();
        jdbc.sql("update ai_engineering_step set handoff='persisted handoff tampering' where run_id=:id and role='java'").param("id",id).update();
        assertThrows(RuntimeException.class,()->recreated.loadPrerequisiteContext(owner,id,List.of("java")),"Persisted handoff must match the result-extracted handoff");
        jdbc.sql("update ai_engineering_step set handoff=:handoff where run_id=:id and role='java'").param("handoff",validHandoff).param("id",id).update();
        UUID otherRun=UUID.randomUUID();
        UUID audit=jdbc.sql("select audit_id from ai_engineering_run where id=:id").param("id",id).query(UUID.class).single();
        jdbc.sql("insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,expires_at) values(:id,:actor,:audit,:approval,'isolated run',:base,3,3000000,now()+interval '30 minutes')")
                .param("id",otherRun).param("actor",owner).param("audit",audit).param("approval",UUID.randomUUID()).param("base",ControlEngineeringService.BASE).update();
        String otherResult=ControlAutonomousPolicy.json(Map.of("handoff","only from another run","files",List.of()));
        jdbc.sql("insert into ai_engineering_step(run_id,seq,role,call_id,max_micros,state,result_json,result_sha,handoff,dependencies) values(:run,1,'test',:call,1,'COMPLETE',:result,:sha,'only from another run','[]')")
                .param("run",otherRun).param("call",UUID.randomUUID()).param("result",otherResult).param("sha",ControlFixture.sha(otherResult)).update();
        assertEquals("test: only from another run",recreated.loadPrerequisiteContext(owner,otherRun,List.of("test")));
        assertThrows(RuntimeException.class,()->recreated.loadPrerequisiteContext(owner,otherRun,List.of("java")),"A completed role in a different run must not satisfy this run's dependency");
        String large=ControlAutonomousPolicy.json(Map.of("handoff","x".repeat(2500)));
        for(int seq=5;seq<=6;seq++){String role="oversize-"+seq;String sha=ControlFixture.sha(role+"|request");jdbc.sql("insert into ai_engineering_step(run_id,seq,role,call_id,max_micros,state,result_json,result_sha,dependencies,handoff,request_sha) values(:run,:seq,:role,:call,1,'COMPLETE',:result,:digest,'[]',:handoff,:request)").param("run",id).param("seq",seq).param("role",role).param("call",UUID.randomUUID()).param("result",large).param("digest",ControlFixture.sha(large)).param("handoff","x".repeat(2500)).param("request",sha).update();}
        assertThrows(RuntimeException.class,()->recreated.loadPrerequisiteContext(owner,id,List.of("oversize-5","oversize-6")));
        String duplicateSha=jdbc.sql("select request_sha from ai_engineering_step where run_id=:id and role='java'").param("id",id).query(String.class).single();
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->jdbc.sql("insert into ai_engineering_step(run_id,seq,role,call_id,max_micros,state,dependencies,request_sha) values(:run,7,'java-duplicate',:call,1,'STARTED','[]',:request)").param("run",id).param("call",UUID.randomUUID()).param("request",duplicateSha).update());
        assertEquals(6L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id").param("id",id).query(Long.class).single());
        orchestration.runNext();assertEquals(4,CALLS.get());
        UUID cancelled=UUID.randomUUID();
        var second=new ControlAutonomousService.Input(cancelled,"Cancel before dispatch",3,3000000);
        String secondToken=response(write(BASE+"/preview",second)).token();
        mvc.perform(write(BASE+"/start",Map.of("task",second,"token",secondToken)).header(AiGatewayCostConsent.HEADER,"3000000")).andExpect(status().isOk());
        mvc.perform(write(BASE+"/"+cancelled+"/cancel",Map.of())).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("CANCELLED"));
        orchestration.runNext();assertEquals(4,CALLS.get());
        jdbc.sql("update ai_engineering_step set state='STARTED' where run_id=:id and role='java'").param("id",id).update();
        jdbc.sql("update ai_engineering_run set state='RUNNING',phase='SPECIALIST_FRONTEND',worker_token=:worker,updated_at=now()-interval '6 minutes' where id=:id")
                .param("worker",UUID.randomUUID()).param("id",id).update();
        recreated.runNext();
        assertEquals("UNCERTAIN",jdbc.sql("select state from ai_engineering_run where id=:id").param("id",id).query(String.class).single(),"Stale STARTED provider effects must become UNCERTAIN, never replayed");
        assertEquals(4,CALLS.get(),"UNCERTAIN provider outcome must not dispatch another specialist");
    }
    @Test void durableBetweenStageRecoveryReusesVerifiedPrerequisiteAndDispatchesDependentOnce()throws Exception{
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);org.mockito.Mockito.when(github.available()).thenReturn(true);
        org.mockito.Mockito.when(github.pinnedTree(ControlEngineeringService.BASE)).thenReturn(Map.of(PATH,"100644:blob:"+BLOB,JAVA_PATH,"100644:blob:"+JAVA_BLOB));
        UUID id=UUID.randomUUID();CALLS.set(0);INTERRUPT_BEFORE_DEPENDENT_DISPATCH.set(true);
        org.mockito.Mockito.when(github.readSources(org.mockito.ArgumentMatchers.eq(ControlEngineeringService.BASE),org.mockito.ArgumentMatchers.anyList())).thenAnswer(inv->{
            List<String> paths=inv.getArgument(1);var files=new ArrayList<ControlGitHubService.SourceFile>();
            if(paths.contains(JAVA_PATH))files.add(new ControlGitHubService.SourceFile(JAVA_PATH,JAVA_BLOB,JAVA_ORIGINAL));
            if(paths.contains(PATH))files.add(new ControlGitHubService.SourceFile(PATH,BLOB,ORIGINAL));
            if(paths.contains(PATH)&&INTERRUPT_BEFORE_DEPENDENT_DISPATCH.compareAndSet(true,false))jdbc.sql("update ai_engineering_run set worker_token=:replacement,updated_at=now()-interval '6 minutes' where id=:id and state='RUNNING'").param("replacement",UUID.randomUUID()).param("id",id).update();
            return files;
        });
        org.mockito.Mockito.when(github.publishAutonomous(org.mockito.ArgumentMatchers.any())).thenAnswer(inv->{UUID run=inv.getArgument(0);jdbc.sql("update ai_engineering_run set publication_started=true where id=:id").param("id",run).update();return new ControlGitHubService.AutomaticPublication(123,ControlEngineeringService.BASE,"mediaos/v54-recovery-"+run);});
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',12000000),('PROVIDER','deepseek',12000000),('TASK','ENGINEERING/CONTROL_ENGINEERING',12000000) on conflict(kind,scope_key) do update set limit_micros=12000000").update();
        var input=new ControlAutonomousService.Input(id,"Recover safely between Java prerequisite and dependent frontend",4,4000000);String token=response(write(BASE+"/preview",input)).token();mvc.perform(write(BASE+"/start",Map.of("task",input,"token",token)).header(AiGatewayCostConsent.HEADER,"4000000")).andExpect(status().isOk());
        orchestration.runNext();
        assertEquals(2,CALLS.get(),"Original worker completes planner and Java, then stops before dependent provider operation");
        assertEquals("RUNNING",jdbc.sql("select state from ai_engineering_run where id=:id").param("id",id).query(String.class).single());
        assertEquals("COMPLETE",jdbc.sql("select state from ai_engineering_step where run_id=:id and role='java'").param("id",id).query(String.class).single());
        assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='frontend'").param("id",id).query(Long.class).single());
        Object[] saved=jdbc.sql("select result_json,result_sha,request_sha,call_id from ai_engineering_step where run_id=:id and role='java'").param("id",id).query((r,n)->new Object[]{r.getString(1),r.getString(2),r.getString(3),r.getObject(4,UUID.class)}).single();
        String durableResult=(String)saved[0],durableSha=(String)saved[1],javaRequestSha=(String)saved[2];UUID javaCall=(UUID)saved[3];
        assertEquals(ControlFixture.sha(durableResult),durableSha,"Stage 1 integrity digest is persisted");
        String reservationBefore=jdbc.sql("select state from ai_gateway_reservation where id=:id").param("id",javaCall).query(String.class).single();assertEquals("SETTLED",reservationBefore);
        assertEquals(2L,jdbc.sql("select count(*) from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id and b.state='SETTLED'").param("id",id).query(Long.class).single());
        assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='frontend' and state='STARTED'").param("id",id).query(Long.class).single());
        assertTrue(jdbc.sql("select updated_at<now()-interval '5 minutes' and worker_token is not null from ai_engineering_run where id=:id").param("id",id).query(Boolean.class).single(),"Interruption boundary is stale and still fenced by a persisted ownership token");
        ControlAutonomousService recovered=new ControlAutonomousService(jdbc,txManager,approvals,runtimePolicy,gatewayProvider,github,engineering,true,ControlEngineeringService.BASE);
        recovered.runNext();
        assertEquals(4,CALLS.get(),"Recovery adds exactly dependent frontend and reviewer dispatches; planner and Java are not replayed");
        assertEquals("READY",jdbc.sql("select state from ai_engineering_run where id=:id").param("id",id).query(String.class).single());
        Object[] after=jdbc.sql("select result_json,result_sha,request_sha,call_id from ai_engineering_step where run_id=:id and role='java'").param("id",id).query((r,n)->new Object[]{r.getString(1),r.getString(2),r.getString(3),r.getObject(4,UUID.class)}).single();
        assertEquals(durableResult,after[0],"The exact completed Stage 1 result remains unchanged");assertEquals(durableSha,after[1]);assertEquals(javaRequestSha,after[2]);assertEquals(javaCall,after[3]);
        assertEquals(ControlFixture.sha((String)after[0]),after[1],"Recovery accepted Stage 1 only after matching its full-result SHA-256");
        assertEquals(1L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='java' and state='COMPLETE'").param("id",id).query(Long.class).single());
        assertEquals(1L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='frontend' and state='COMPLETE'").param("id",id).query(Long.class).single());
        assertEquals(1L,jdbc.sql("select count(*) from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id and s.role='java'").param("id",id).query(Long.class).single(),"No duplicate Stage 1 reservation");
        assertEquals(1L,jdbc.sql("select count(*) from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id and s.role='frontend' and b.state='SETTLED'").param("id",id).query(Long.class).single(),"Stage 2 has exactly one settled provider reservation");
        assertEquals(4L,jdbc.sql("select count(*) from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id and b.state='SETTLED'").param("id",id).query(Long.class).single());
        assertEquals("SETTLED",jdbc.sql("select state from ai_gateway_reservation where id=:id").param("id",javaCall).query(String.class).single());
        assertTrue(OUTBOUND_BODIES.stream().anyMatch(body->body.contains("Helper exposes value() returning a bounded string.")&&body.contains("Prerequisite results")),"Dependent Stage 2 receives the persisted, verified prerequisite handoff");
        assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='frontend' and request_sha is null").param("id",id).query(Long.class).single());
        assertEquals(1,jdbc.sql("select publication_started::int from ai_engineering_run where id=:id").param("id",id).query(Integer.class).single());
        org.mockito.Mockito.verify(github,org.mockito.Mockito.times(1)).publishAutonomous(id);
    }
    @Test void corruptedPrerequisiteBlocksDependentDuringDurableRecovery()throws Exception{
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);org.mockito.Mockito.when(github.available()).thenReturn(true);
        org.mockito.Mockito.when(github.pinnedTree(ControlEngineeringService.BASE)).thenReturn(Map.of(PATH,"100644:blob:"+BLOB,JAVA_PATH,"100644:blob:"+JAVA_BLOB));
        UUID id=UUID.randomUUID();CALLS.set(0);INTERRUPT_BEFORE_DEPENDENT_DISPATCH.set(true);
        org.mockito.Mockito.when(github.readSources(org.mockito.ArgumentMatchers.eq(ControlEngineeringService.BASE),org.mockito.ArgumentMatchers.anyList())).thenAnswer(inv->{List<String> paths=inv.getArgument(1);var files=new ArrayList<ControlGitHubService.SourceFile>();if(paths.contains(JAVA_PATH))files.add(new ControlGitHubService.SourceFile(JAVA_PATH,JAVA_BLOB,JAVA_ORIGINAL));if(paths.contains(PATH))files.add(new ControlGitHubService.SourceFile(PATH,BLOB,ORIGINAL));if(paths.contains(PATH)&&INTERRUPT_BEFORE_DEPENDENT_DISPATCH.compareAndSet(true,false))jdbc.sql("update ai_engineering_run set worker_token=:replacement,updated_at=now()-interval '6 minutes' where id=:id and state='RUNNING'").param("replacement",UUID.randomUUID()).param("id",id).update();return files;});
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',12000000),('PROVIDER','deepseek',12000000),('TASK','ENGINEERING/CONTROL_ENGINEERING',12000000) on conflict(kind,scope_key) do update set limit_micros=12000000").update();
        var input=new ControlAutonomousService.Input(id,"Reject corrupted prerequisite during dependent recovery",4,4000000);String token=response(write(BASE+"/preview",input)).token();mvc.perform(write(BASE+"/start",Map.of("task",input,"token",token)).header(AiGatewayCostConsent.HEADER,"4000000")).andExpect(status().isOk());orchestration.runNext();
        assertEquals(2,CALLS.get());assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='frontend'").param("id",id).query(Long.class).single());
        jdbc.sql("update ai_engineering_step set result_json=:tampered where run_id=:id and role='java'").param("tampered",ControlAutonomousPolicy.json(Map.of("handoff","tampered prerequisite","files",List.of()))).param("id",id).update();
        ControlAutonomousService recovered=new ControlAutonomousService(jdbc,txManager,approvals,runtimePolicy,gatewayProvider,github,engineering,true,ControlEngineeringService.BASE);recovered.runNext();
        assertEquals(2,CALLS.get(),"Corrupt completed prerequisite is rejected before Stage 2 provider dispatch");
        assertEquals("BLOCKED",jdbc.sql("select state from ai_engineering_run where id=:id").param("id",id).query(String.class).single());
        assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='frontend'").param("id",id).query(Long.class).single());
        assertEquals(2L,jdbc.sql("select count(*) from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id and b.state='SETTLED'").param("id",id).query(Long.class).single());
    }
    @Test void definitivePrerequisiteSourceValidationFailureBlocksDependentsAcrossServiceRecreation()throws Exception{
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);org.mockito.Mockito.when(github.available()).thenReturn(true);
        org.mockito.Mockito.when(github.pinnedTree(ControlEngineeringService.BASE)).thenReturn(Map.of(PATH,"100644:blob:"+BLOB,JAVA_PATH,"100644:blob:"+JAVA_BLOB));
        org.mockito.Mockito.when(github.readSources(org.mockito.ArgumentMatchers.eq(ControlEngineeringService.BASE),org.mockito.ArgumentMatchers.anyList()))
                .thenReturn(List.of(new ControlGitHubService.SourceFile(JAVA_PATH,JAVA_BLOB,JAVA_ORIGINAL+" // pinned content mismatch")));
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',12000000),('PROVIDER','deepseek',12000000),('TASK','ENGINEERING/CONTROL_ENGINEERING',12000000) on conflict(kind,scope_key) do update set limit_micros=12000000").update();
        UUID id=UUID.randomUUID();CALLS.set(0);var input=new ControlAutonomousService.Input(id,"Implement helper then dependent frontend using verified result",4,4000000);
        String token=response(write(BASE+"/preview",input)).token();mvc.perform(write(BASE+"/start",Map.of("task",input,"token",token)).header(AiGatewayCostConsent.HEADER,"4000000")).andExpect(status().isOk());
        orchestration.runNext();
        assertEquals("BLOCKED",jdbc.sql("select state from ai_engineering_run where id=:id").param("id",id).query(String.class).single());
        assertTrue(jdbc.sql("select summary from ai_engineering_run where id=:id").param("id",id).query(String.class).single().contains("Pinned source digest mismatch"),"Definitive application validation failure is durably visible");
        assertEquals(2,orchestration.loadPlan(id,ControlEngineeringService.BASE,input.instruction(),List.of(PATH,JAVA_PATH)).size());
        assertEquals(List.of("java"),orchestration.loadPlan(id,ControlEngineeringService.BASE,input.instruction(),List.of(PATH,JAVA_PATH)).get(1).dependsOn());
        assertEquals(1L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='development' and state='COMPLETE'").param("id",id).query(Long.class).single(),"Only the planning stage completed");
        assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='java' and state='COMPLETE'").param("id",id).query(Long.class).single(),"Failed prerequisite has no accepted complete result or handoff");
        assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='java' and handoff is not null").param("id",id).query(Long.class).single());
        assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='frontend'").param("id",id).query(Long.class).single(),"Dependent stage is not persisted");
        assertEquals(1,CALLS.get(),"Only the planner provider call occurs; prerequisite and dependent specialists are never dispatched");
        assertEquals(1L,jdbc.sql("select count(*) from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id").param("id",id).query(Long.class).single(),"Only planner reservation exists");
        assertEquals(0L,jdbc.sql("select count(*) from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id and s.role in ('java','frontend')").param("id",id).query(Long.class).single());
        assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_run where id=:id and candidate_json is not null").param("id",id).query(Long.class).single(),"No incomplete candidate is persisted");
        assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_run where id=:id and publication_started").param("id",id).query(Long.class).single());
        org.mockito.Mockito.verify(github,org.mockito.Mockito.never()).publishAutonomous(org.mockito.ArgumentMatchers.any());
        mvc.perform(get(BASE+"/"+id).with(authentication(session(actor,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("BLOCKED")).andExpect(jsonPath("$.summary").value(org.hamcrest.Matchers.containsString("Pinned source digest mismatch")));
        long reservations=jdbc.sql("select count(*) from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id").param("id",id).query(Long.class).single();
        ControlAutonomousService recreated=new ControlAutonomousService(jdbc,txManager,approvals,runtimePolicy,gatewayProvider,github,engineering,true,ControlEngineeringService.BASE);
        recreated.runNext();
        assertEquals("BLOCKED",jdbc.sql("select state from ai_engineering_run where id=:id").param("id",id).query(String.class).single());
        assertEquals(1,CALLS.get(),"Recreated service does not automatically redispatch any stage");
        assertEquals(reservations,jdbc.sql("select count(*) from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id").param("id",id).query(Long.class).single());
        assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='frontend'").param("id",id).query(Long.class).single());
        org.mockito.Mockito.verify(github,org.mockito.Mockito.never()).publishAutonomous(org.mockito.ArgumentMatchers.any());
    }
    @Test void duplicateAndConflictingHandoffReplayCannotReplaceOrRedispatchAcceptedResult()throws Exception{
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);org.mockito.Mockito.when(github.available()).thenReturn(true);
        org.mockito.Mockito.when(github.pinnedTree(ControlEngineeringService.BASE)).thenReturn(Map.of(PATH,"100644:blob:"+BLOB,JAVA_PATH,"100644:blob:"+JAVA_BLOB));
        org.mockito.Mockito.when(github.readSources(org.mockito.ArgumentMatchers.eq(ControlEngineeringService.BASE),org.mockito.ArgumentMatchers.anyList())).thenAnswer(inv->{List<String> paths=inv.getArgument(1);var files=new ArrayList<ControlGitHubService.SourceFile>();if(paths.contains(JAVA_PATH))files.add(new ControlGitHubService.SourceFile(JAVA_PATH,JAVA_BLOB,JAVA_ORIGINAL));if(paths.contains(PATH))files.add(new ControlGitHubService.SourceFile(PATH,BLOB,ORIGINAL));return files;});
        org.mockito.Mockito.when(github.publishAutonomous(org.mockito.ArgumentMatchers.any())).thenAnswer(inv->{UUID run=inv.getArgument(0);jdbc.sql("update ai_engineering_run set publication_started=true where id=:id").param("id",run).update();return new ControlGitHubService.AutomaticPublication(123,ControlEngineeringService.BASE,"mediaos/v54-handoff-replay-"+run);});
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',12000000),('PROVIDER','deepseek',12000000),('TASK','ENGINEERING/CONTROL_ENGINEERING',12000000) on conflict(kind,scope_key) do update set limit_micros=12000000").update();
        UUID id=UUID.randomUUID();CALLS.set(0);var input=new ControlAutonomousService.Input(id,"Prove durable handoff identity rejects duplicate and conflicting replay",4,4000000);
        String token=response(write(BASE+"/preview",input)).token();mvc.perform(write(BASE+"/start",Map.of("task",input,"token",token)).header(AiGatewayCostConsent.HEADER,"4000000")).andExpect(status().isOk());orchestration.runNext();
        assertEquals("READY",jdbc.sql("select state from ai_engineering_run where id=:id").param("id",id).query(String.class).single());
        var original=jdbc.sql("select seq,call_id,request_sha,result_json,result_sha,handoff from ai_engineering_step where run_id=:id and role='java' and state='COMPLETE'").param("id",id).query((r,n)->new Object[]{r.getInt(1),r.getObject(2,UUID.class),r.getString(3),r.getString(4),r.getString(5),r.getString(6)}).single();
        String originalResult=(String)original[3],originalDigest=(String)original[4],requestSha=(String)original[2],handoff=(String)original[5];
        assertEquals(ControlFixture.sha(originalResult),originalDigest);assertEquals(1L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='java' and state='COMPLETE'").param("id",id).query(Long.class).single());
        long reservationsBefore=jdbc.sql("select count(*) from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id").param("id",id).query(Long.class).single();
        assertEquals(4,reservationsBefore,"Initial four pipeline calls each own one reservation");
        assertEquals(4,CALLS.get(),"Initial pipeline makes exactly four synthetic provider calls");
        long dependentBefore=jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='frontend' and state='COMPLETE'").param("id",id).query(Long.class).single();
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->jdbc.sql("insert into ai_engineering_step(run_id,seq,role,call_id,max_micros,state,result_json,result_sha,dependencies,handoff,request_sha) values(:run,5,'java-replay',:call,310000,'COMPLETE',:result,:digest,'[]',:handoff,:request)")
                .param("run",id).param("call",UUID.randomUUID()).param("result",originalResult).param("digest",originalDigest).param("handoff",handoff).param("request",requestSha).update(),"Identical accepted handoff identity cannot be persisted twice");
        String conflicting=originalResult.replace("Helper exposes value()","Conflicting replay exposes different value()");assertNotEquals(originalResult,conflicting);
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->jdbc.sql("insert into ai_engineering_step(run_id,seq,role,call_id,max_micros,state,result_json,result_sha,dependencies,handoff,request_sha) values(:run,5,'java-conflict',:call,310000,'COMPLETE',:result,:digest,'[]','conflicting handoff',:request)")
                .param("run",id).param("call",UUID.randomUUID()).param("result",conflicting).param("digest",ControlFixture.sha(conflicting)).param("request",requestSha).update(),"Conflicting result cannot overwrite or duplicate the accepted identity");
        assertEquals(originalResult,jdbc.sql("select result_json from ai_engineering_step where run_id=:id and role='java'").param("id",id).query(String.class).single());
        assertEquals(originalDigest,jdbc.sql("select result_sha from ai_engineering_step where run_id=:id and role='java'").param("id",id).query(String.class).single());
        assertEquals(1L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and request_sha=:request").param("id",id).param("request",requestSha).query(Long.class).single());
        assertEquals(1L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='java' and state='COMPLETE' and handoff=:handoff").param("id",id).param("handoff",handoff).query(Long.class).single(),"Exactly one accepted logical prerequisite handoff exists after both rejected duplicate inserts");
        ControlAutonomousService recovered=new ControlAutonomousService(jdbc,txManager,approvals,runtimePolicy,gatewayProvider,github,engineering,true,ControlEngineeringService.BASE);
        jdbc.sql("update ai_engineering_run set state='RUNNING',phase='AI_REVIEW',worker_token=:worker,publication_started=false,pr_number=null,commit_sha=null,branch=null,updated_at=now()-interval '6 minutes' where id=:id").param("worker",UUID.randomUUID()).param("id",id).update();recovered.runNext();
        assertEquals(4,CALLS.get(),"Replaying completed pipeline must reuse confirmed stages without provider redispatch");
        assertEquals(reservationsBefore,jdbc.sql("select count(*) from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id").param("id",id).query(Long.class).single());
        assertEquals(dependentBefore,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='frontend' and state='COMPLETE'").param("id",id).query(Long.class).single());
        assertEquals(originalResult,jdbc.sql("select result_json from ai_engineering_step where run_id=:id and role='java'").param("id",id).query(String.class).single());
        assertEquals(originalDigest,jdbc.sql("select result_sha from ai_engineering_step where run_id=:id and role='java'").param("id",id).query(String.class).single());
        assertEquals(1L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='java' and state='COMPLETE' and handoff=:handoff").param("id",id).param("handoff",handoff).query(Long.class).single(),"Replay leaves one accepted logical handoff, with zero accepted duplicates");
    }
    @Test void cancellationAndExpiredAuthorizationBlockDependentCalls()throws Exception{
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);org.mockito.Mockito.when(github.available()).thenReturn(true);
        org.mockito.Mockito.when(github.pinnedTree(ControlEngineeringService.BASE)).thenReturn(Map.of(PATH,"100644:blob:"+BLOB,JAVA_PATH,"100644:blob:"+JAVA_BLOB));
        org.mockito.Mockito.when(github.readSources(org.mockito.ArgumentMatchers.eq(ControlEngineeringService.BASE),org.mockito.ArgumentMatchers.anyList())).thenAnswer(inv->{List<String> paths=inv.getArgument(1);if(paths.contains(PATH)){String stop=STOP_AFTER_PREREQUISITE.getAndSet("");if("CANCEL".equals(stop))jdbc.sql("update ai_engineering_run set cancel_requested=true where state='RUNNING' and used_calls=2").update();if("EXPIRE".equals(stop))jdbc.sql("update ai_engineering_run set expires_at=now()-interval '1 second' where state='RUNNING' and used_calls=2").update();}var files=new ArrayList<ControlGitHubService.SourceFile>();if(paths.contains(PATH))files.add(new ControlGitHubService.SourceFile(PATH,BLOB,ORIGINAL));if(paths.contains(JAVA_PATH))files.add(new ControlGitHubService.SourceFile(JAVA_PATH,JAVA_BLOB,JAVA_ORIGINAL));return files;});
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',12000000),('PROVIDER','deepseek',12000000),('TASK','ENGINEERING/CONTROL_ENGINEERING',12000000) on conflict(kind,scope_key) do update set limit_micros=12000000").update();
        for(String stop:List.of("CANCEL","EXPIRE")){
            CALLS.set(0);STOP_AFTER_PREREQUISITE.set(stop);UUID id=UUID.randomUUID();var input=new ControlAutonomousService.Input(id,"Stop before dependent",4,4000000);
            String token=response(write(BASE+"/preview",input)).token();mvc.perform(write(BASE+"/start",Map.of("task",input,"token",token)).header(AiGatewayCostConsent.HEADER,"4000000")).andExpect(status().isOk());
            orchestration.runNext();assertEquals(2,CALLS.get(),stop+" must stop before the dependent specialist call");
            assertEquals("CANCEL".equals(stop)?"CANCELLED":"BLOCKED",jdbc.sql("select state from ai_engineering_run where id=:id").param("id",id).query(String.class).single());
            assertEquals(1L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and state='COMPLETE' and role='java'").param("id",id).query(Long.class).single());
            assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='frontend'").param("id",id).query(Long.class).single());
        }
    }
    @Test void conflictingStageEditsBlockConsolidationBeforeReviewOrPublication()throws Exception{
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);
        org.mockito.Mockito.when(github.available()).thenReturn(true);
        org.mockito.Mockito.when(github.pinnedTree(ControlEngineeringService.BASE)).thenReturn(Map.of(TEST_PATH,"100644:blob:"+ControlGitHubScope.blobSha(TEST_ORIGINAL)));
        org.mockito.Mockito.when(github.readSources(org.mockito.ArgumentMatchers.eq(ControlEngineeringService.BASE),org.mockito.ArgumentMatchers.anyList())).thenAnswer(inv->{
            List<String> paths=inv.getArgument(1);return paths.contains(TEST_PATH)?List.of(new ControlGitHubService.SourceFile(TEST_PATH,ControlGitHubScope.blobSha(TEST_ORIGINAL),TEST_ORIGINAL)):List.of();
        });
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',12000000),('PROVIDER','deepseek',12000000),('TASK','ENGINEERING/CONTROL_ENGINEERING',12000000) on conflict(kind,scope_key) do update set limit_micros=12000000").update();
        UUID id=UUID.randomUUID();CALLS.set(0);CONFLICT_CANDIDATE.set(true);
        try{
            var input=new ControlAutonomousService.Input(id,"Implement helper and related test without overlapping edits",4,4000000);
            String token=response(write(BASE+"/preview",input)).token();
            mvc.perform(write(BASE+"/start",Map.of("task",input,"token",token)).header(AiGatewayCostConsent.HEADER,"4000000")).andExpect(status().isOk());
            orchestration.runNext();
            assertEquals(3,CALLS.get(),"Conflict is discovered after the two stage proposals and before reviewer dispatch");
            assertEquals("BLOCKED",jdbc.sql("select state from ai_engineering_run where id=:id").param("id",id).query(String.class).single());
            assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_run where id=:id and candidate_json is not null").param("id",id).query(Long.class).single());
            assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_run where id=:id and publication_started").param("id",id).query(Long.class).single());
            assertEquals(3L,jdbc.sql("select count(*) from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id and b.state='SETTLED'").param("id",id).query(Long.class).single());
        }finally{CONFLICT_CANDIDATE.set(false);}
    }
    @Test void ambiguousSpecialistOutcomeRemainsUncertainAndReconciliationVisibleAcrossRecovery()throws Exception{
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);org.mockito.Mockito.when(github.available()).thenReturn(true);
        org.mockito.Mockito.when(github.pinnedTree(ControlEngineeringService.BASE)).thenReturn(Map.of(PATH,"100644:blob:"+BLOB,JAVA_PATH,"100644:blob:"+JAVA_BLOB));
        org.mockito.Mockito.when(github.readSources(org.mockito.ArgumentMatchers.eq(ControlEngineeringService.BASE),org.mockito.ArgumentMatchers.anyList())).thenAnswer(inv->{List<String> paths=inv.getArgument(1);var files=new ArrayList<ControlGitHubService.SourceFile>();if(paths.contains(JAVA_PATH))files.add(new ControlGitHubService.SourceFile(JAVA_PATH,JAVA_BLOB,JAVA_ORIGINAL));if(paths.contains(PATH))files.add(new ControlGitHubService.SourceFile(PATH,BLOB,ORIGINAL));return files;});
        org.mockito.Mockito.when(github.publishAutonomous(org.mockito.ArgumentMatchers.any())).thenAnswer(inv->{fail("An ambiguous specialist result must never reach publication");return null;});
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',12000000),('PROVIDER','deepseek',12000000),('TASK','ENGINEERING/CONTROL_ENGINEERING',12000000) on conflict(kind,scope_key) do update set limit_micros=12000000").update();
        UUID id=UUID.randomUUID();CALLS.set(0);FAIL_PROVIDER_CALL_NUMBER.set(2);
        var input=new ControlAutonomousService.Input(id,"Preserve an ambiguous Java provider outcome without redispatch",4,4000000);
        String token=response(write(BASE+"/preview",input)).token();mvc.perform(write(BASE+"/start",Map.of("task",input,"token",token)).header(AiGatewayCostConsent.HEADER,"4000000")).andExpect(status().isOk());
        orchestration.runNext();
        assertEquals(2,CALLS.get(),"Planner succeeds and the Java provider operation has exactly one ambiguous synthetic attempt");
        assertEquals("UNCERTAIN",jdbc.sql("select state from ai_engineering_run where id=:id").param("id",id).query(String.class).single());
        assertEquals("COMPLETE",jdbc.sql("select state from ai_engineering_step where run_id=:id and role='development'").param("id",id).query(String.class).single());
        assertEquals("UNCERTAIN",jdbc.sql("select state from ai_engineering_step where run_id=:id and role='java'").param("id",id).query(String.class).single());
        assertEquals("UNCERTAIN",jdbc.sql("select b.state from ai_engineering_step s join ai_gateway_reservation b on b.id=s.call_id where s.run_id=:id and s.role='java'").param("id",id).query(String.class).single(),"The maximum-cost reservation stays held for reconciliation");
        assertEquals(1L,jdbc.sql("select count(*) from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id and s.role='java' and b.state='UNCERTAIN'").param("id",id).query(Long.class).single());
        assertEquals("FAILED",jdbc.sql("select c.status from ai_call_ledger c join ai_engineering_step s on s.call_id=c.id where s.run_id=:id and s.role='java'").param("id",id).query(String.class).single());
        assertEquals(0L,jdbc.sql("select count(*) from ai_gateway_reconciliation r join ai_engineering_step s on s.call_id=r.reservation_id where s.run_id=:id and s.role='java'").param("id",id).query(Long.class).single(),"No synthetic/automatic reconciliation evidence is fabricated");
        assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='frontend'").param("id",id).query(Long.class).single());
        assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_run where id=:id and candidate_json is not null or id=:id and publication_started").param("id",id).query(Long.class).single());
        mvc.perform(get(BASE+"/"+id).with(authentication(session(actor,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("UNCERTAIN")).andExpect(jsonPath("$.steps[1].role").value("java")).andExpect(jsonPath("$.steps[1].state").value("UNCERTAIN")).andExpect(jsonPath("$.steps[1].reservationState").value("UNCERTAIN"));
        ControlAutonomousService recreated=new ControlAutonomousService(jdbc,txManager,approvals,runtimePolicy,gatewayProvider,github,engineering,true,ControlEngineeringService.BASE);
        jdbc.sql("update ai_engineering_run set cancel_requested=true,expires_at=now()-interval '1 second',updated_at=now()-interval '6 minutes' where id=:id").param("id",id).update();
        recreated.runNext();
        assertEquals(2,CALLS.get(),"Repeated recovery after recreation cannot redispatch or create duplicate provider calls");
        assertEquals(2L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id").param("id",id).query(Long.class).single());
        assertEquals(2L,jdbc.sql("select count(*) from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id").param("id",id).query(Long.class).single());
        assertEquals("UNCERTAIN",jdbc.sql("select state from ai_engineering_run where id=:id").param("id",id).query(String.class).single(),"Cancellation and authorization expiry do not erase the ambiguous outcome");
        assertEquals("UNCERTAIN",jdbc.sql("select b.state from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id and s.role='java'").param("id",id).query(String.class).single());
        assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='frontend'").param("id",id).query(Long.class).single());
        org.mockito.Mockito.verify(github,org.mockito.Mockito.never()).publishAutonomous(org.mockito.ArgumentMatchers.any());
    }
    @Test void staleRecoveryRollsBackRunStepAndReservationOnLaterStatementFailure()throws Exception{
        var fixture=staleStartedFixture("Rollback stale provider recovery atomically");
        UUID expired=UUID.randomUUID();insertExpiredQueuedRun(expired);
        assertEquals("RUNNING",independentString("select state from ai_engineering_run where id='"+fixture.run()+"'"));
        assertEquals("STARTED",independentString("select state from ai_engineering_step where run_id='"+fixture.run()+"'"));
        assertEquals("RESERVED",independentString("select state from ai_gateway_reservation where id='"+fixture.call()+"'"));
        installImmediateRecoveryFailure(expired);
        try{
            assertThrows(RuntimeException.class,orchestration::runNext,"Injected failure in the final stale-recovery SQL operation must abort its transaction");
            assertEquals("RUNNING",independentString("select state from ai_engineering_run where id='"+fixture.run()+"'"));
            assertEquals("STARTED",independentString("select state from ai_engineering_step where run_id='"+fixture.run()+"'"));
            assertEquals("RESERVED",independentString("select state from ai_gateway_reservation where id='"+fixture.call()+"'"));
            assertEquals(0L,Long.parseLong(independentString("select count(*) from ai_engineering_step where run_id='"+fixture.run()+"' and role<>'java'")));
            assertEquals(0,CALLS.get());
            org.mockito.Mockito.verify(github,org.mockito.Mockito.never()).publishAutonomous(org.mockito.ArgumentMatchers.any());
            assertNull(independentString("select candidate_json from ai_engineering_run where id='"+fixture.run()+"'"));
        }finally{dropImmediateRecoveryFailure();}
        orchestration.runNext();
        assertEquals("UNCERTAIN",independentString("select state from ai_engineering_run where id='"+fixture.run()+"'"));
        assertEquals("UNCERTAIN",independentString("select state from ai_engineering_step where run_id='"+fixture.run()+"'"));
        assertEquals("RESERVED",independentString("select state from ai_gateway_reservation where id='"+fixture.call()+"'"));
        assertEquals("CANCELLED",independentString("select state from ai_engineering_run where id='"+expired+"'"));
        assertEquals(0,CALLS.get(),"Stale STARTED provider effects are never redispatched");
        org.mockito.Mockito.verify(github,org.mockito.Mockito.never()).publishAutonomous(org.mockito.ArgumentMatchers.any());
    }
    @Test void deferredConstraintCommitFailureRollsBackStaleRecoveryTransaction()throws Exception{
        var fixture=staleStartedFixture("Deferred commit failure stale recovery");
        assertEquals("RUNNING",independentString("select state from ai_engineering_run where id='"+fixture.run()+"'"));
        assertEquals("STARTED",independentString("select state from ai_engineering_step where run_id='"+fixture.run()+"'"));
        assertEquals("RESERVED",independentString("select state from ai_gateway_reservation where id='"+fixture.call()+"'"));
        installDeferredRecoveryFailure(fixture.run());
        try{
            RuntimeException failure=assertThrows(RuntimeException.class,orchestration::runNext,"Deferred constraint must reject commit of stale recovery");
            assertTrue(allMessages(failure).contains("task004 injected deferred commit failure"),allMessages(failure));
            assertEquals("RUNNING",independentString("select state from ai_engineering_run where id='"+fixture.run()+"'"));
            assertEquals("STARTED",independentString("select state from ai_engineering_step where run_id='"+fixture.run()+"'"));
            assertEquals("RESERVED",independentString("select state from ai_gateway_reservation where id='"+fixture.call()+"'"));
            assertEquals("1",independentString("select count(*) from ai_engineering_step where run_id='"+fixture.run()+"'"));
            assertNull(independentString("select candidate_json from ai_engineering_run where id='"+fixture.run()+"'"));
            assertEquals(0,CALLS.get());
            org.mockito.Mockito.verify(github,org.mockito.Mockito.never()).publishAutonomous(org.mockito.ArgumentMatchers.any());
        }finally{dropDeferredRecoveryFailure();}
        orchestration.runNext();
        assertEquals("UNCERTAIN",independentString("select state from ai_engineering_run where id='"+fixture.run()+"'"));
        assertEquals("UNCERTAIN",independentString("select state from ai_engineering_step where run_id='"+fixture.run()+"'"));
        assertEquals("RESERVED",independentString("select state from ai_gateway_reservation where id='"+fixture.call()+"'"));
        assertEquals(0,CALLS.get());
    }
    private record StaleStarted(UUID run,UUID call){}
    private StaleStarted staleStartedFixture(String instruction){
        UUID id=UUID.randomUUID(),audit=UUID.randomUUID(),call=UUID.randomUUID();String who="director:task004-atomicity";
        jdbc.sql("insert into ai_control_engineering_audit(id,actor_id) values(:id,:actor)").param("id",audit).param("actor",who).update();
        jdbc.sql("insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,expires_at,state,phase,worker_token,used_calls,committed_micros,updated_at) values(:id,:actor,:audit,:approval,:instruction,:base,4,4000000,now()+interval '30 minutes','RUNNING','SPECIALIST_JAVA',:worker,1,310000,now()-interval '6 minutes')")
                .param("id",id).param("actor",who).param("audit",audit).param("approval",UUID.randomUUID()).param("instruction",instruction).param("base",ControlEngineeringService.BASE).param("worker",UUID.randomUUID()).update();
        jdbc.sql("insert into ai_engineering_step(run_id,seq,role,call_id,max_micros,state) values(:id,1,'java',:call,310000,'STARTED')").param("id",id).param("call",call).update();
        jdbc.sql("insert into ai_gateway_reservation(id,principal_id,episode_id,task_id,approval_id,provider,held_micros,state) values(:call,:actor,'ENGINEERING','CONTROL_ENGINEERING',:approval,'deepseek',310000,'RESERVED')")
                .param("call",call).param("actor",who).param("approval",UUID.randomUUID()).update();
        return new StaleStarted(id,call);
    }
    private void insertExpiredQueuedRun(UUID id){
        UUID audit=UUID.randomUUID();String who="director:task004-atomicity";
        jdbc.sql("insert into ai_control_engineering_audit(id,actor_id) values(:id,:actor)").param("id",audit).param("actor",who).update();
        jdbc.sql("insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,expires_at,state) values(:id,:actor,:audit,:approval,'expired fault sentinel',:base,4,4000000,now()-interval '1 minute','QUEUED')")
                .param("id",id).param("actor",who).param("audit",audit).param("approval",UUID.randomUUID()).param("base",ControlEngineeringService.BASE).update();
    }
    private String independentString(String sql)throws Exception{
        try(var connection=dataSource.getConnection();var statement=connection.createStatement();var result=statement.executeQuery(sql)){return result.next()?result.getString(1):null;}
    }
    private void installImmediateRecoveryFailure(UUID sentinel){
        jdbc.sql("create function public.task004_atomicity_immediate_fail() returns trigger language plpgsql as $$ begin if old.id='"+sentinel+"'::uuid and new.state='CANCELLED' then raise exception 'task004 injected later recovery statement failure'; end if; return new; end $$").update();
        jdbc.sql("create trigger task004_atomicity_immediate_fail before update of state on ai_engineering_run for each row execute function public.task004_atomicity_immediate_fail()").update();
    }
    private void dropImmediateRecoveryFailure(){jdbc.sql("drop trigger if exists task004_atomicity_immediate_fail on ai_engineering_run").update();jdbc.sql("drop function if exists public.task004_atomicity_immediate_fail()").update();}
    private void installDeferredRecoveryFailure(UUID target){
        jdbc.sql("create function public.task004_atomicity_deferred_fail() returns trigger language plpgsql as $$ begin if new.id='"+target+"'::uuid and new.state='UNCERTAIN' then raise exception 'task004 injected deferred commit failure'; end if; return new; end $$").update();
        jdbc.sql("create constraint trigger task004_atomicity_deferred_fail after update on ai_engineering_run deferrable initially deferred for each row execute function public.task004_atomicity_deferred_fail()").update();
    }
    private void dropDeferredRecoveryFailure(){jdbc.sql("drop trigger if exists task004_atomicity_deferred_fail on ai_engineering_run").update();jdbc.sql("drop function if exists public.task004_atomicity_deferred_fail()").update();}
    private static String allMessages(Throwable error){var messages=new StringBuilder();for(Throwable e=error;e!=null;e=e.getCause())messages.append(e.getMessage()).append('\n');return messages.toString();}
    @Test void staleStartedProviderEffectBecomesUncertainAndIsNeverReplayed()throws Exception{
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        UUID id=UUID.randomUUID();CALLS.set(0);
        var input=new ControlAutonomousService.Input(id,"Recover a persisted in-flight provider effect conservatively",4,4000000);
        UUID audit=UUID.randomUUID();String actor="director:task004-synthetic-recovery";
        jdbc.sql("insert into ai_control_engineering_audit(id,actor_id) values(:id,:actor)").param("id",audit).param("actor",actor).update();
        jdbc.sql("insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,expires_at) values(:id,:actor,:audit,:approval,:instruction,:base,4,4000000,now()+interval '30 minutes')")
                .param("id",id).param("actor",actor).param("audit",audit).param("approval",UUID.randomUUID()).param("instruction",input.instruction()).param("base",ControlEngineeringService.BASE).update();
        UUID worker=UUID.randomUUID(),call=UUID.randomUUID(),approval=UUID.randomUUID();
        jdbc.sql("update ai_engineering_run set state='RUNNING',phase='SPECIALIST_JAVA',worker_token=:worker,used_calls=1,committed_micros=310000,updated_at=now()-interval '6 minutes' where id=:id")
                .param("worker",worker).param("id",id).update();
        jdbc.sql("insert into ai_engineering_step(run_id,seq,role,call_id,max_micros,state) values(:id,1,'java',:call,310000,'STARTED')")
                .param("id",id).param("call",call).update();
        jdbc.sql("insert into ai_gateway_reservation(id,principal_id,episode_id,task_id,approval_id,provider,held_micros,state) values(:call,:actor,'ENGINEERING','CONTROL_ENGINEERING',:approval,'deepseek',310000,'RESERVED')")
                .param("call",call).param("actor",actor).param("approval",approval).update();
        assertTrue(jdbc.sql("select updated_at<now()-interval '5 minutes' and worker_token=:worker from ai_engineering_run where id=:id")
                .param("worker",worker).param("id",id).query(Boolean.class).single(),"Fixture has a valid owner token and is past the recovery lease");
        ControlAutonomousService recovered=new ControlAutonomousService(jdbc,txManager,approvals,runtimePolicy,gatewayProvider,github,engineering,true,ControlEngineeringService.BASE);
        recovered.runNext();
        assertEquals("UNCERTAIN",jdbc.sql("select state from ai_engineering_step where run_id=:id and role='java'").param("id",id).query(String.class).single());
        assertEquals("UNCERTAIN",jdbc.sql("select state from ai_engineering_run where id=:id").param("id",id).query(String.class).single());
        assertEquals(0,CALLS.get(),"An already-started provider effect must never be replayed after stale recovery");
        assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='frontend'").param("id",id).query(Long.class).single(),"Dependent execution must not consume an unverified result");
        assertEquals("RESERVED",jdbc.sql("select state from ai_gateway_reservation where id=:call").param("call",call).query(String.class).single(),"Ambiguous financial reservation remains held for reconciliation");
    }
    @Test void simultaneousServiceWorkersCannotDuplicateTheInFlightStage()throws Exception{
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);org.mockito.Mockito.when(github.available()).thenReturn(true);
        org.mockito.Mockito.when(github.pinnedTree(ControlEngineeringService.BASE)).thenReturn(Map.of(PATH,"100644:blob:"+BLOB,JAVA_PATH,"100644:blob:"+JAVA_BLOB));
        org.mockito.Mockito.when(github.readSources(org.mockito.ArgumentMatchers.eq(ControlEngineeringService.BASE),org.mockito.ArgumentMatchers.anyList())).thenAnswer(inv->{List<String> paths=inv.getArgument(1);var files=new ArrayList<ControlGitHubService.SourceFile>();if(paths.contains(JAVA_PATH))files.add(new ControlGitHubService.SourceFile(JAVA_PATH,JAVA_BLOB,JAVA_ORIGINAL));if(paths.contains(PATH))files.add(new ControlGitHubService.SourceFile(PATH,BLOB,ORIGINAL));return files;});
        org.mockito.Mockito.when(github.publishAutonomous(org.mockito.ArgumentMatchers.any())).thenAnswer(inv->{UUID run=inv.getArgument(0);jdbc.sql("update ai_engineering_run set publication_started=true where id=:id").param("id",run).update();return new ControlGitHubService.AutomaticPublication(123,ControlEngineeringService.BASE,"mediaos/v54-concurrent-"+run);});
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',12000000),('PROVIDER','deepseek',12000000),('TASK','ENGINEERING/CONTROL_ENGINEERING',12000000) on conflict(kind,scope_key) do update set limit_micros=12000000").update();
        UUID id=UUID.randomUUID();CALLS.set(0);BLOCK_FIRST_PROVIDER_CALL.set(true);PROVIDER_ENTERED=new java.util.concurrent.CountDownLatch(1);RELEASE_PROVIDER=new java.util.concurrent.CountDownLatch(1);
        var input=new ControlAutonomousService.Input(id,"Prove concurrent workers do not duplicate provider stages",4,4000000);
        String token=response(write(BASE+"/preview",input)).token();mvc.perform(write(BASE+"/start",Map.of("task",input,"token",token)).header(AiGatewayCostConsent.HEADER,"4000000")).andExpect(status().isOk());
        Thread first=new Thread(orchestration::runNext,"task004-worker-one");first.start();
        try{
            assertTrue(PROVIDER_ENTERED.await(5,java.util.concurrent.TimeUnit.SECONDS),"First worker must enter the synthetic provider call");
            ControlAutonomousService second=new ControlAutonomousService(jdbc,txManager,approvals,runtimePolicy,gatewayProvider,github,engineering,true,ControlEngineeringService.BASE);
            second.runNext();
            assertEquals(1,CALLS.get(),"Second service must not dispatch while the first owns the RUNNING lease");
            assertEquals(1L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and state='STARTED'").param("id",id).query(Long.class).single());
        }finally{RELEASE_PROVIDER.countDown();first.join(10000);BLOCK_FIRST_PROVIDER_CALL.set(false);}
        assertFalse(first.isAlive(),"First worker should finish after provider release");
        String runState=jdbc.sql("select state||'/'||phase||'/'||coalesce(summary,'') from ai_engineering_run where id=:id").param("id",id).query(String.class).single();
        assertEquals("READY",runState.split("/",2)[0],runState+"; calls="+CALLS.get()+"; steps="+jdbc.sql("select string_agg(role||':'||state,',') from ai_engineering_step where run_id=:id").param("id",id).query(String.class).single());
        assertEquals(4,CALLS.get(),"Exactly one planner, two specialists and one reviewer may be dispatched");
        assertEquals(4L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id").param("id",id).query(Long.class).single());
    }
    @Test void staleWorkerTokenFencesCompletedHandoffAndDependentDispatch()throws Exception{
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);org.mockito.Mockito.when(github.available()).thenReturn(true);
        org.mockito.Mockito.when(github.pinnedTree(ControlEngineeringService.BASE)).thenReturn(Map.of(PATH,"100644:blob:"+BLOB,JAVA_PATH,"100644:blob:"+JAVA_BLOB));
        org.mockito.Mockito.when(github.readSources(org.mockito.ArgumentMatchers.eq(ControlEngineeringService.BASE),org.mockito.ArgumentMatchers.anyList())).thenAnswer(inv->{List<String> paths=inv.getArgument(1);var files=new ArrayList<ControlGitHubService.SourceFile>();if(paths.contains(JAVA_PATH))files.add(new ControlGitHubService.SourceFile(JAVA_PATH,JAVA_BLOB,JAVA_ORIGINAL));if(paths.contains(PATH))files.add(new ControlGitHubService.SourceFile(PATH,BLOB,ORIGINAL));return files;});
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',12000000),('PROVIDER','deepseek',12000000),('TASK','ENGINEERING/CONTROL_ENGINEERING',12000000) on conflict(kind,scope_key) do update set limit_micros=12000000").update();
        UUID id=UUID.randomUUID();CALLS.set(0);CONFLICT_CANDIDATE.set(false);FENCE_AFTER_JAVA.set(true);
        try{
            var input=new ControlAutonomousService.Input(id,"Fence stale worker before prerequisite completion",4,4000000);
            String token=response(write(BASE+"/preview",input)).token();mvc.perform(write(BASE+"/start",Map.of("task",input,"token",token)).header(AiGatewayCostConsent.HEADER,"4000000")).andExpect(status().isOk());
            orchestration.runNext();
            assertEquals(2,CALLS.get(),"A fenced worker may not proceed to a dependent stage");
            assertEquals("STARTED",jdbc.sql("select state from ai_engineering_step where run_id=:id and role='java'").param("id",id).query(String.class).single(),"Superseded worker must not persist an untrusted completion");
            assertTrue(jdbc.sql("select handoff from ai_engineering_step where run_id=:id and role='java'").param("id",id).query(String.class).optional().isEmpty());
            assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and role='frontend'").param("id",id).query(Long.class).single());
            assertEquals("RUNNING",jdbc.sql("select state from ai_engineering_run where id=:id").param("id",id).query(String.class).single(),"The replacement lease remains isolated from stale-worker failure writes");
        }finally{FENCE_AFTER_JAVA.set(false);}
    }
    @Test void oversizedDirectorInstructionIsRejectedBeforeProviderDispatch()throws Exception{
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);
        org.mockito.Mockito.when(github.available()).thenReturn(true);
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        CALLS.set(0);
        OUTBOUND_BODIES.clear();
        UUID id=UUID.randomUUID();
        var atLimit=new ControlAutonomousService.Input(id,"é".repeat(12000),3,3000000);
        var oversized=new ControlAutonomousService.Input(id,atLimit.instruction()+"é",3,3000000);
        String token=response(write(BASE+"/preview",atLimit)).token();
        long reservations=jdbc.sql("select count(*) from ai_gateway_reservation").query(Long.class).single();
        mvc.perform(write(BASE+"/preview",oversized)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Engineering request rejected; refresh task state."));
        mvc.perform(write(BASE+"/start",Map.of("task",oversized,"token",token))
                .header(AiGatewayCostConsent.HEADER,"3000000")).andExpect(status().isConflict());
        orchestration.runNext();
        assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_run where id=:id").param("id",id).query(Long.class).single());
        assertEquals(reservations,jdbc.sql("select count(*) from ai_gateway_reservation").query(Long.class).single());
        assertEquals(0,CALLS.get(),"Oversized Director input must not reach the provider");
        assertTrue(OUTBOUND_BODIES.isEmpty());
    }
    @Test void parentOwnedChildIsExcludedFromWorkerSelectionAndRecovery()throws Exception{
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);
        org.mockito.Mockito.when(github.available()).thenReturn(true);
        org.mockito.Mockito.when(github.pinnedTree(ControlEngineeringService.BASE)).thenReturn(Map.of(PATH,"100644:blob:"+BLOB,JAVA_PATH,"100644:blob:"+JAVA_BLOB));
        org.mockito.Mockito.when(github.readSources(org.mockito.ArgumentMatchers.eq(ControlEngineeringService.BASE),org.mockito.ArgumentMatchers.anyList())).thenAnswer(inv->{
            List<String> paths=inv.getArgument(1);var files=new ArrayList<ControlGitHubService.SourceFile>();
            if(paths.contains(PATH))files.add(new ControlGitHubService.SourceFile(PATH,BLOB,ORIGINAL));
            if(paths.contains(JAVA_PATH))files.add(new ControlGitHubService.SourceFile(JAVA_PATH,JAVA_BLOB,JAVA_ORIGINAL));
            return files;
        });
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',12000000),('PROVIDER','deepseek',12000000),('TASK','ENGINEERING/CONTROL_ENGINEERING',12000000) on conflict(kind,scope_key) do update set limit_micros=12000000").update();
        UUID audit=UUID.randomUUID(),parent=UUID.randomUUID(),child=UUID.randomUUID(),standalone=UUID.randomUUID();
        org.mockito.Mockito.when(github.publishAutonomous(standalone)).thenAnswer(inv->{
            assertEquals(1,jdbc.sql("update ai_engineering_run set publication_started=true where id=:id and parent_id is null and state='RUNNING' and phase='PUBLISHING' and candidate_sha=reviewed_sha")
                    .param("id",standalone).update(),"Synthetic publication must start from the reviewed standalone candidate");
            return new ControlGitHubService.AutomaticPublication(123,ControlEngineeringService.BASE,"mediaos/v54-run-"+standalone);
        });
        UUID parentApproval=UUID.randomUUID(),childApproval=UUID.randomUUID(),runApproval=UUID.randomUUID();
        String actorName="director:task005-c2b1-worker-isolation";
        String zeros="0".repeat(64),base=ControlEngineeringService.BASE;
        jdbc.sql("insert into ai_control_engineering_audit(id,actor_id) values(:audit,:actor)").param("audit",audit).param("actor",actorName).update();
        new TransactionTemplate(txManager).executeWithoutResult(status -> {
            jdbc.sql("""
                    insert into ai_engineering_parent_plan(id,actor_id,audit_id,approval_id,request_sha,instruction,instruction_sha,
                      base_commit,policy_json,policy_sha,catalog_sha,max_children,child_call_limit,planning_review_calls,max_calls,
                      max_micros,expires_at,state)
                    values(:parent,:actor,:audit,:approval,:request,'synthetic parent plan',:instruction,:base,'{}',:policy,:catalog,
                      2,3,2,8,2000000,now()+interval '30 minutes','QUEUED')
                    """).param("parent",parent).param("actor",actorName).param("audit",audit).param("approval",parentApproval)
                    .param("request",zeros).param("instruction",zeros).param("base",base).param("policy",zeros).param("catalog",zeros).update();
            jdbc.sql("insert into ai_engineering_parent_child(parent_id,package_key,ordinal,child_run_id,allocated_calls,allocated_micros,role_path_sha) values(:parent,'synthetic-child',1,:child,3,1000000,:sha)")
                    .param("parent",parent).param("child",child).param("sha",zeros).update();
            jdbc.sql("""
                    insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,
                      expires_at,state,phase,worker_token,updated_at,parent_id,package_key)
                    values(:child,:actor,:audit,:approval,'synthetic parent-owned child',:base,3,1000000,
                      now()+interval '30 minutes','PARENT_PENDING','PARENT_PENDING',:worker,now()-interval '6 minutes',:parent,'synthetic-child')
                    """).param("child",child).param("actor",actorName).param("audit",audit).param("approval",childApproval).param("base",base)
                    .param("worker",UUID.randomUUID()).param("parent",parent).update();
        });
        jdbc.sql("""
                insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,
                  expires_at,state,phase,updated_at)
                values(:id,:actor,:audit,:approval,'eligible standalone synthetic run',:base,4,4000000,
                  now()+interval '30 minutes','QUEUED','QUEUED',now())
                """).param("id",standalone).param("actor",actorName).param("audit",audit).param("approval",runApproval).param("base",base).update();

        orchestration.runNext();

        assertEquals("PARENT_PENDING",jdbc.sql("select state from ai_engineering_run where id=:id").param("id",child).query(String.class).single(),
                "The actual worker's stale interrupted/requeue recovery SQL must leave parent-owned rows untouched");
        assertEquals("QUEUED",jdbc.sql("select state from ai_engineering_parent_plan where id=:id").param("id",parent).query(String.class).single());
        assertEquals(0,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id").param("id",child).query(Long.class).single());
        assertEquals(0,jdbc.sql("select count(*) from ai_gateway_reservation where task_id=:id").param("id",child.toString()).query(Long.class).single());
        assertEquals(4,CALLS.get(),"Only the eligible standalone run reaches the deterministic synthetic provider");
        assertEquals("READY",jdbc.sql("select state from ai_engineering_run where id=:id").param("id",standalone).query(String.class).single());
        assertEquals(4L,jdbc.sql("select count(*) from ai_gateway_reservation b join ai_engineering_step s on s.call_id=b.id where s.run_id=:id and b.state='SETTLED'").param("id",standalone).query(Long.class).single());
        assertEquals(4,PROVIDER_ATTRIBUTION.size(),"Each standalone stage must be attributed to its own in-flight ledger row");
        assertEquals(List.of("development","java","frontend","review"),PROVIDER_ATTRIBUTION.stream().sorted(Comparator.comparingInt(ProviderAttribution::sequence)).map(ProviderAttribution::role).toList());
        assertTrue(PROVIDER_ATTRIBUTION.stream().allMatch(call->standalone.equals(call.runId())),"All four calls belong to the standalone run");
        assertEquals(4,PROVIDER_ATTRIBUTION.stream().map(ProviderAttribution::reservationId).distinct().count(),"Each standalone stage has its own gateway reservation");
        assertTrue(PROVIDER_ATTRIBUTION.stream().noneMatch(ProviderAttribution::containsParentChildData),"No captured request includes parent-child instruction data");
        for(ProviderAttribution call:PROVIDER_ATTRIBUTION)
            assertEquals("SETTLED",jdbc.sql("select b.state from ai_gateway_reservation b where b.id=:id").param("id",call.reservationId()).query(String.class).single());
        assertTrue(OUTBOUND_BODIES.stream().noneMatch(body->body.contains(child.toString())||body.contains("synthetic parent-owned child")),
                "No outbound synthetic provider request may contain or identify the parent-owned child");
    }
    @Test void strictScopeAndDependencies(){
        var tree=Map.of(PATH,"100644:blob:"+BLOB);
        String saved=ControlAutonomousPolicy.json(Map.of("handoff","verified prerequisite"));
        assertEquals("java: verified prerequisite",ControlAutonomousPolicy.dependencyContext("java",saved,4000));
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.dependencyContext("java",ControlAutonomousPolicy.json(Map.of("handoff","x".repeat(4000))),4000));
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.dependencyContext("java",ControlAutonomousPolicy.json(Map.of("handoff"," ")),4000));
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.dependencyContext("java","verified prerequisite",4000));
        var a=new ControlAutonomousPolicy.Assignment("frontend","Fix",List.of(PATH),List.of());
        String change=ControlAutonomousPolicy.json(Map.of("baseCommit",ControlEngineeringService.BASE,"files",List.of(Map.of("path",PATH,"content","body { max-width:100%; }")),"handoff","Scoped CSS proposal ready for review."));
        assertEquals(1,ControlAutonomousPolicy.changes(change,a,ControlEngineeringService.BASE,tree,Map.of(PATH,BLOB)).size());
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.changes(change,a,ControlEngineeringService.BASE,tree,Map.of()));
        var plan=Map.of("assignments",List.of(Map.of("role","frontend","instruction","Fix","paths",List.of(PATH),"dependsOn",List.of("java"))));
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.plan(ControlAutonomousPolicy.json(plan),List.of(PATH),3));
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.verdict("{\"approved\":\"true\",\"summary\":\"bad\"}"));
    }
}
