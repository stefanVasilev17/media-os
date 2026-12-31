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

@EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:(5432|55467)/media_os")
@SpringBootTest(classes=ControlAutonomousHttpTest.App.class,webEnvironment=SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@TestPropertySource(properties={"spring.datasource.url=${CI_POSTGRES_URL}","spring.datasource.username=media_os","spring.datasource.password=media_os","spring.jpa.hibernate.ddl-auto=none","spring.session.jdbc.initialize-schema=never","mediaos.local-auth.enabled=true","mediaos.director-security.enabled=false","mediaos.google-auth.enabled=false","mediaos.ai.control-engineering.enabled=true","mediaos.ai.control-engineering.ongoing-enabled=true","mediaos.ai.control-engineering.single-trial-micros=310000","mediaos.ai.control-autonomous.enabled=true","RAILWAY_GIT_COMMIT_SHA="+ControlEngineeringService.BASE,"mediaos.control.github.base-commit="+ControlEngineeringService.BASE})
class ControlAutonomousHttpTest {
    static final AtomicInteger CALLS=new AtomicInteger();
    static boolean shot04,studio,studioCorrection;
    static final UUID STUDIO_REVISION=UUID.fromString("11111111-1111-4111-8111-111111111111");
    static final UUID STUDIO_VERSION=UUID.fromString("22222222-2222-4222-8222-222222222222");
    static final String SCENE="remotion-engine/src/episodes/ep0072/Shot04GeneratedScene.tsx", ASSET="remotion-engine/src/cinematic-v4/TestPremium.tsx";
    static final String OBSOLETE="remotion-engine/src/episodes/ep0072/ObsoleteVisual.tsx";
    static final String SCENE_BEFORE="export const Scene = () => null;\n", SCENE_AFTER="export const Scene = () => <mesh />;\n", ASSET_TEXT="export const TestPremium = () => <mesh />;\n";
    @BeforeEach void resetTransport(){
        CALLS.set(0);shot04=false;studio=false;studioCorrection=false;
        // These tests use only the disposable loopback database checked by the class guard.
        jdbc.sql("update ai_gateway_reservation set created_at=now()-interval '2 minutes' where episode_id='ENGINEERING' and task_id='CONTROL_ENGINEERING' and state='SETTLED'").update();
        jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',12000000),('PROVIDER','deepseek',12000000),('TASK','ENGINEERING/CONTROL_ENGINEERING',12000000) on conflict(kind,scope_key) do update set limit_micros=12000000").update();
    }
    static final String PATH="frontend/src/styles/controlCenter.css", ORIGINAL=".example { color: red; }";
    static final String BLOB=ControlGitHubScope.blobSha(ORIGINAL);
    @Configuration @EnableAutoConfiguration(exclude={HibernateJpaAutoConfiguration.class,JpaRepositoriesAutoConfiguration.class})
    @Import({LocalDirectorSecurityConfiguration.class,GlobalCreationPreflightFilter.class,ControlCenterController.class,ControlCenterService.class,ControlOperationsController.class,ControlDelegationService.class,ControlExecutionService.class,ControlEngineeringController.class,ControlAutonomousController.class,ControlAutonomousService.class,ControlProductionReleases.class,ControlGitHubController.class,PreviewAuthorizationService.class,AiRuntimePolicyService.class,NativeDirectorSceneChatController.class})
    static class App {
        @Bean UniversalAiGateway gateway(DataSource ds,AiRuntimePolicyService policy){
            var route=com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.routeFor("deepseek-flash","FAKE");
            var pro=com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.routeFor("deepseek-v4-pro","FAKE");
            var transport=ProviderAdapters.deepSeek((endpoint,key,body)->{
                int run=CALLS.incrementAndGet();
                if(studioCorrection){
                    assertEquals(EngineeringDailyPolicy.FLASH,body.get("model"));
                    var messages=(List<?>)body.get("messages");
                    Map<String,Object> message;String finish;
                    if(run==1){
                        message=Map.of("content","","reasoning_content","synthetic-invalid","tool_calls",List.of(
                            Map.of("type","function","id","invalid-1","function",Map.of("name","read_source","arguments",ControlAutonomousPolicy.json(Map.of("path",PATH)))),
                            Map.of("type","function","id","invalid-2","function",Map.of("name","task_status","arguments","{\"extra\":true}"))));
                        finish="tool_calls";
                    }else if(run==2){
                        assertEquals(2,messages.size());
                        assertTrue(messages.toString().contains("rejected before any tool ran"));
                        assertFalse(messages.toString().contains("synthetic-invalid"));
                        message=Map.of("content","","reasoning_content","synthetic-corrected","tool_calls",List.of(
                            Map.of("type","function","id","corrected-1","function",Map.of("name","read_source","arguments",ControlAutonomousPolicy.json(Map.of("path",PATH))))));
                        finish="tool_calls";
                    }else if(run==3){
                        assertEquals(4,messages.size());assertTrue(messages.get(3).toString().contains(ORIGINAL));
                        message=Map.of("content","Verified source after bounded correction.");finish="stop";
                    }else throw new AssertionError("Unexpected correction call");
                    return Map.of("id","studio-correction-"+run,"choices",List.of(Map.of("finish_reason",finish,"message",message)),
                        "usage",Map.of("prompt_tokens",10,"completion_tokens",5));
                }
                if(studio){
                    assertEquals(EngineeringDailyPolicy.FLASH,body.get("model"));
                    assertTrue(body.containsKey("tools"));
                    var messages=(List<?>)body.get("messages");
                    Map<String,Object> message;
                    String finish;
                    if(run==1){
                        assertEquals(2,messages.size());
                        message=Map.of("content","","reasoning_content","synthetic-first","tool_calls",List.of(Map.of("type","function","id","studio-1","function",
                            Map.of("name","find_sources","arguments","{\"query\":\"control center\"}"))));
                        finish="tool_calls";
                    }else if(run==2){
                        assertEquals(4,messages.size());
                        assertTrue(messages.get(3).toString().contains(PATH));
                        message=Map.of("content","","reasoning_content","synthetic-second","tool_calls",List.of(
                            Map.of("type","function","id","studio-2","function",Map.of("name","read_source","arguments",ControlAutonomousPolicy.json(Map.of("path",PATH)))),
                            Map.of("type","function","id","studio-3","function",Map.of("name","production_memory","arguments","{\"part\":\"rules\",\"scope\":\"VISUAL\",\"offset\":\"0\"}")),
                            Map.of("type","function","id","studio-4","function",Map.of("name","validate_scene_patch","arguments",ControlAutonomousPolicy.json(Map.of(
                                "revision",STUDIO_REVISION.toString(),"version",STUDIO_VERSION.toString(),
                                "patch",ControlAutonomousPolicy.json(Map.of("baseVersion",STUDIO_VERSION.toString(),"edits",List.of()))))))));
                        finish="tool_calls";
                    }else if(run==3){
                        assertEquals(8,messages.size());
                        assertTrue(messages.get(5).toString().contains(ORIGINAL));
                        assertTrue(messages.get(6).toString().contains("Synthetic visual rule"));
                        assertTrue(messages.get(7).toString().contains("REJECTED"));
                        assertTrue(messages.get(7).toString().contains("SYNTHETIC_RENDERER_DIAGNOSTIC"));
                        message=Map.of("content","Pinned source and approved project context inspected.");
                        finish="stop";
                    }else throw new AssertionError("Unexpected Studio provider call");
                    return Map.of("id","studio-fake-"+run,"choices",List.of(Map.of("finish_reason",finish,"message",message)),
                        "usage",Map.of("prompt_tokens",10,"completion_tokens",5));
                }
                String output=shot04?switch(run){
                    case 1->{
                        assertTrue(body.toString().contains("Prepared pinned source"));
                        assertTrue(body.toString().contains(SCENE_BEFORE.trim()));
                        yield ControlAutonomousPolicy.json(Map.of("search","ep0072"));
                    }
                    case 2->ControlAutonomousPolicy.json(Map.of("read",List.of(SCENE,OBSOLETE)));
                    case 3->ControlAutonomousPolicy.json(Map.of("changes",List.of(
                        Map.of("op","patch","path",SCENE,"before","null","after","<group />"),Map.of("op","create","path",ASSET,"content",ASSET_TEXT),
                        Map.of("op","delete","path",OBSOLETE,"content",com.fasterxml.jackson.databind.node.NullNode.getInstance())),"done",true));
                    case 4->"{\"approved\":false,\"summary\":\"Use the requested mesh rather than a group.\"}";
                    case 5->{
                        assertTrue(body.toString().contains("Use the requested mesh"));
                        yield ControlAutonomousPolicy.json(Map.of("changes",List.of(Map.of("op","patch","path",SCENE,"before","<group />","after","<mesh />")),"done",true));
                    }
                    case 6->"{\"approved\":true,\"summary\":\"Multi-file test draft; no build performed.\"}";
                    default->throw new AssertionError("Unexpected scene provider call");
                }:switch(run){
                    case 1->ControlAutonomousPolicy.json(Map.of("assignments",List.of(Map.of("role","frontend","instruction","Fix mobile width","paths",List.of(PATH),"dependsOn",List.of()))));
                    case 2->ControlAutonomousPolicy.json(Map.of("baseCommit",ControlEngineeringService.BASE,"files",List.of(Map.of("path",PATH,"content",".example { max-width: 100%; }"))));
                    case 4->ControlAutonomousPolicy.json(Map.of("baseCommit",ControlEngineeringService.BASE,"files",List.of(Map.of("path",PATH,"content",".example { min-width: 0; }"))));
                    case 3,5->"{\"approved\":true,\"summary\":\"Scoped mobile fix; test before release.\"}";
                    default->throw new AssertionError("Unexpected provider call");
                };
                return Map.of("id","fake-"+run,"choices",List.of(Map.of("finish_reason","stop","message",Map.of("content",output))),"usage",Map.of("prompt_tokens",10,"completion_tokens",5));
            });
            return new UniversalAiGateway(new RegistryMap(Map.of(com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.FLASH_ROUTE,route,com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.PRO_ROUTE,pro)),(q,r)->policy.engineeringPaidAiEnabled()&&ControlAutonomousService.permits(q,r),ref->Optional.of("synthetic"),new JdbcAiBudget(ds),(r,u)->3,Map.of(Protocol.CHAT_COMPLETIONS,transport),(r,q)->com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.cap(r.model(),q.maxOutputTokens()));
        }
        @Bean DirectorGatewayBridge bridge(UniversalAiGateway g,ObjectMapper m){return new DirectorGatewayBridge(g,m,"deepseek-v4-pro",true,100);}
    }
    @Autowired MockMvc mvc;@Autowired JdbcClient jdbc;@Autowired ObjectMapper mapper;
    @MockitoBean ReviewedSceneReleaseService reviewedSceneReleases;
    @MockitoBean com.architecturalthinking.mediaos.workflow.ReviewedSceneRenderService reviewedSceneRenders;
    @MockitoBean ControlGitHubService github;@MockitoBean ControlEngineeringService engineering;@MockitoBean ControlRailwayProduction railway; @Autowired ControlAutonomousService orchestration;
    @MockitoBean UniversalSceneVersionStore universal;
    @MockitoBean ProductionMemoryService memory;@MockitoBean EpisodeWorkspaceService workspace;
    @MockitoBean EpisodeDirectorOverviewController nativeDirector;
    final UUID actor=UUID.randomUUID();
    static final String BASE="/api/v1/control/development/runs";
    private UsernamePasswordAuthenticationToken session(UUID actor,String role){return new UsernamePasswordAuthenticationToken(new LocalDirectorPrincipal(actor,"synthetic"),null,List.of(new SimpleGrantedAuthority(role)));}
    private MockHttpServletRequestBuilder write(String url,Object body)throws Exception{return post(url).with(authentication(session(actor,"ROLE_DIRECTOR"))).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));}
    private JsonNodeWrapper response(MockHttpServletRequestBuilder r)throws Exception{return new JsonNodeWrapper(mapper.readTree(mvc.perform(r).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()));}
    record JsonNodeWrapper(com.fasterxml.jackson.databind.JsonNode n){String token(){return n.get("token").asText();}}
    @Test void boundedAuthorizationThroughDurableExactCommitVerification()throws Exception{
        String candidate="c".repeat(40), corrected="d".repeat(40), deployment=UUID.randomUUID().toString(), previous=UUID.randomUUID().toString();
        org.mockito.Mockito.when(railway.preflight(ControlEngineeringService.BASE)).thenReturn(new ControlRailwayProduction.Live(previous,ControlEngineeringService.BASE));
        org.mockito.Mockito.when(railway.available()).thenReturn(true);
        org.mockito.Mockito.when(railway.target()).thenReturn("local-production");
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);
        org.mockito.Mockito.when(github.available()).thenReturn(true);
        org.mockito.Mockito.when(github.pinnedTree(ControlEngineeringService.BASE)).thenReturn(Map.of(PATH,"100644:blob:"+BLOB,
                "railway.json","100644:blob:"+BLOB,"Dockerfile.backend","100644:blob:"+BLOB));
        org.mockito.Mockito.when(github.readSources(ControlEngineeringService.BASE,List.of(PATH))).thenReturn(List.of(new ControlGitHubService.SourceFile(PATH,BLOB,ORIGINAL)));
        org.mockito.Mockito.when(github.publishAutonomous(org.mockito.ArgumentMatchers.any())).thenAnswer(inv->{
            UUID id=inv.getArgument(0);
            assertEquals(1L,jdbc.sql("select count(*) from ai_engineering_run where id=:id and candidate_sha=reviewed_sha and state='RUNNING'").param("id",id).query(Long.class).single());
            int round=jdbc.sql("select correction_round from ai_engineering_run where id=:id").param("id",id).query(Integer.class).single();
            String sha=round==0?candidate:corrected, branch="mediaos/v54-run-"+id+(round==0?"":"-r1");
            jdbc.sql("update ai_engineering_run set publication_started=true,pr_number=:pr,commit_sha=:sha,branch=:branch where id=:id")
                .param("id",id).param("pr",123+round).param("sha",sha).param("branch",branch).update();
            return new ControlGitHubService.AutomaticPublication(123+round,sha,branch);
        });
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',12000000),('PROVIDER','deepseek',12000000),('TASK','ENGINEERING/CONTROL_ENGINEERING',12000000) on conflict(kind,scope_key) do update set limit_micros=12000000").update();
        UUID id=UUID.randomUUID();
        org.mockito.Mockito.when(railway.dispatch(candidate)).thenAnswer(inv->{
            assertEquals("DISPATCHING",jdbc.sql("select state from ai_engineering_release where run_id=:id and commit_sha=:sha")
                    .param("id",id).param("sha",candidate).query(String.class).single());
            return deployment;
        });
        org.mockito.Mockito.when(railway.result(deployment,candidate))
                .thenThrow(new IllegalStateException("temporary fetch failure"))
                .thenReturn(new ControlRailwayProduction.Result("PENDING",null),new ControlRailwayProduction.Result("BUILD_FAILED",PATH+":1:1 TS1005"));
        var input=new ControlAutonomousService.Input(id,"Fix mobile width",5,5000000);
        var preview=response(write(BASE+"/preview",input));
        assertTrue(preview.n().path("permissions").asText().contains("Each exact SHA needs Approve & Deploy"));
        String token=preview.token();
        var start=Map.of("task",input,"token",token);
        mvc.perform(write(BASE+"/start",start)).andExpect(status().isPreconditionRequired());
        var changed=new ControlAutonomousService.Input(id,"Changed instruction",5,5000000);
        mvc.perform(write(BASE+"/start",Map.of("task",changed,"token",token)).header(AiGatewayCostConsent.HEADER,"5000000")).andExpect(status().isConflict());
        mvc.perform(write(BASE+"/start",start).header(AiGatewayCostConsent.HEADER,"5000000")).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("QUEUED"));
        mvc.perform(write(BASE+"/start",start).header(AiGatewayCostConsent.HEADER,"5000000")).andExpect(status().isConflict());
        assertEquals(0,CALLS.get());
        mvc.perform(get(BASE+"/"+id).with(authentication(session(UUID.randomUUID(),"ROLE_DIRECTOR")))).andExpect(status().isConflict());
        mvc.perform(get(BASE+"/"+id).with(authentication(session(actor,"ROLE_VIEWER")))).andExpect(status().isForbidden());
        orchestration.runNext();
        mvc.perform(get(BASE+"/"+id).with(authentication(session(actor,"ROLE_DIRECTOR")))).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("READY")).andExpect(jsonPath("$.prNumber").value(123)).andExpect(jsonPath("$.usedCalls").value(3)).andExpect(jsonPath("$.steps.length()").value(3))
                .andExpect(jsonPath("$.releases[0].state").value("AWAITING_APPROVAL"));
        assertEquals(3,CALLS.get());
        String deploy=BASE+"/"+id+"/deploy";
        mvc.perform(post(deploy).with(authentication(session(actor,"ROLE_DIRECTOR"))).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("commitSha",candidate)))).andExpect(status().isForbidden());
        mvc.perform(write(deploy,Map.of("commitSha",corrected))).andExpect(status().isConflict());
        org.mockito.Mockito.verify(railway,org.mockito.Mockito.never()).dispatch(org.mockito.ArgumentMatchers.any());
        mvc.perform(write(deploy,Map.of("commitSha",candidate))).andExpect(status().isOk()).andExpect(jsonPath("$.releases[0].state").value("APPROVED"));
        mvc.perform(write(deploy,Map.of("commitSha",candidate))).andExpect(status().isConflict());
        orchestration.runNext();
        for(String state:List.of("PENDING","PENDING","BUILD_FAILED")){
            jdbc.sql("update ai_engineering_release set checked_at=now()-interval '21 seconds' where run_id=:id").param("id",id).update();
            orchestration.runNext();
            mvc.perform(get(BASE+"/"+id).with(authentication(session(actor,"ROLE_DIRECTOR"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.releases[0].state").value(state));
        }
        assertEquals(5,CALLS.get());
        mvc.perform(get(BASE+"/"+id).with(authentication(session(actor,"ROLE_DIRECTOR"))))
            .andExpect(jsonPath("$.releases[1].state").value("AWAITING_APPROVAL"))
            .andExpect(jsonPath("$.commitSha").value(corrected)).andExpect(jsonPath("$.usedCalls").value(5));
        mvc.perform(write(deploy,Map.of("commitSha",candidate))).andExpect(status().isConflict());
        org.mockito.Mockito.verify(railway,org.mockito.Mockito.times(1)).dispatch(org.mockito.ArgumentMatchers.any());
        mvc.perform(write(deploy,Map.of("commitSha",corrected))).andExpect(status().isOk());
        // Model crash after durable intent without receipt; a restart must not replay the deployment.
        jdbc.sql("update ai_engineering_release set state='DISPATCHING',dispatch_at=now()-interval '6 minutes' where run_id=:id and round=1")
                .param("id",id).update();
        orchestration.runNext();
        mvc.perform(get(BASE+"/"+id).with(authentication(session(actor,"ROLE_DIRECTOR"))))
            .andExpect(jsonPath("$.releases[1].state").value("UNCERTAIN"));
        org.mockito.Mockito.verify(railway,org.mockito.Mockito.times(1)).dispatch(org.mockito.ArgumentMatchers.any());
        assertEquals(5L,jdbc.sql("select count(*) from ai_gateway_reservation where episode_id='ENGINEERING' and state='SETTLED' and principal_id=(select actor_id from ai_engineering_run where id=:run)").param("run",id).query(Long.class).single());
        assertTrue(jdbc.sql("select committed_micros<=max_micros from ai_engineering_run where id=:id").param("id",id).query(Boolean.class).single());
        UUID cancelled=UUID.randomUUID();
        var second=new ControlAutonomousService.Input(cancelled,"Cancel before dispatch",3,3000000);
        String secondToken=response(write(BASE+"/preview",second)).token();
        mvc.perform(write(BASE+"/start",Map.of("task",second,"token",secondToken)).header(AiGatewayCostConsent.HEADER,"3000000")).andExpect(status().isOk());
        mvc.perform(write(BASE+"/"+cancelled+"/cancel",Map.of())).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("CANCELLED"));
        orchestration.runNext();assertEquals(5,CALLS.get());
        // Only the synthetic receipt created by this test: don't fence the independent SHOT fixture.
        jdbc.sql("delete from ai_engineering_release where run_id=:id").param("id",id).update();
    }
    @Test
    void shot04RunsApprovedCorrectionAndRealPublisherAgainstFakeProviders()throws Exception{
        shot04=true;
        String base=ControlEngineeringService.BASE, path=SCENE;
        String source=SCENE_BEFORE, next=SCENE_AFTER;
        String repo="stefanVasilev17/media-os", ref="feature/shot04", baseTree="1".repeat(40), tree="2".repeat(40), sha="3".repeat(40);
        UUID id=UUID.randomUUID();String branch="mediaos/v54-run-"+id;
        var actorContext=org.springframework.security.core.context.SecurityContextHolder.createEmptyContext();
        actorContext.setAuthentication(session(actor,"ROLE_DIRECTOR"));
        org.springframework.security.core.context.SecurityContextHolder.setContext(actorContext);
        Shot04RevisionFixture f;
        try {f=Shot04RevisionFixture.insert(jdbc,DirectorIdentity.requireDirector().auditName(),base);}
        finally {org.springframework.security.core.context.SecurityContextHolder.clearContext();}
        var writes=new ArrayList<String>();
        var evidenceSha=new java.util.concurrent.atomic.AtomicReference<>(sha);
        var publisher=new ControlGitHubService(null,engineering,null,jdbc,new org.springframework.jdbc.datasource.DataSourceTransactionManager(ds),mapper,true,"fake-token",ref,base){
            @Override com.fasterxml.jackson.databind.JsonNode request(String method,String url,Object payload){
                String blob=ControlGitHubScope.blobSha(source);
                if(method.equals("POST"))writes.add(url);
                var response=switch(url){
                    case "/git/trees"->{
                        var request=mapper.valueToTree(payload);
                        assertEquals(baseTree,request.path("base_tree").asText());
                        assertEquals(3,request.path("tree").size());
                        assertEquals(OBSOLETE,request.path("tree").get(2).path("path").asText());
                        assertTrue(request.path("tree").get(2).path("sha").isNull());
                        assertEquals(path,request.path("tree").get(0).path("path").asText());
                        assertEquals(next,request.path("tree").get(0).path("content").asText());
                        assertEquals(ASSET,request.path("tree").get(1).path("path").asText());
                        assertEquals(ASSET_TEXT,request.path("tree").get(1).path("content").asText());
                        yield Map.of("sha",tree);
                    }
                    case "/git/commits"->{assertEquals(List.of(base),((Map<?,?>)payload).get("parents"));yield Map.of("sha",sha);}
                    case "/git/refs"->{assertEquals(Map.of("ref","refs/heads/"+branch,"sha",sha),payload);yield Map.of("object",Map.of("sha",sha));}
                    case "/pulls"->{assertEquals(true,((Map<?,?>)payload).get("draft"));yield Map.of("number",72,"draft",true,
                            "head",Map.of("sha",sha,"ref",branch,"repo",Map.of("full_name",repo)),"base",Map.of("ref",ref,"repo",Map.of("full_name",repo)));}
                    default->{
                        if(url.equals("/git/ref/heads/"+ref))yield Map.of("object",Map.of("sha",base));
                        if(url.equals("/git/ref/heads/"+branch))yield Map.of("object",Map.of("sha",sha));
                        if(url.equals("/pulls/72"))yield Map.of("state","open","draft",true,"merged",false,
                            "head",Map.of("sha",sha,"ref",branch,"repo",Map.of("full_name",repo)),
                            "base",Map.of("sha",base,"ref",ref,"repo",Map.of("full_name",repo)));
                        if(url.equals("/commits/"+sha+"/check-runs?per_page=50"))yield Map.of("total_count",1,"check_runs",List.of(
                            Map.of("head_sha",evidenceSha.get(),"name","Build","status","completed","conclusion","failure")));
                        if(url.equals("/commits/"+sha+"/status?per_page=50"))yield Map.of("sha",sha,"statuses",List.of());
                        for(String read:List.of(path,OBSOLETE))if(url.equals("/contents/"+read+"?ref="+base))
                            yield Map.of("type","file","path",read,"encoding","base64","size",source.length(),"sha",blob,"content",Base64.getEncoder().encodeToString(source.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                        if(url.equals("/git/commits/"+base))yield Map.of("sha",base,"tree",Map.of("sha",baseTree));
                        if(url.equals("/git/commits/"+sha))yield Map.of("sha",sha,"tree",Map.of("sha",tree),"parents",List.of(Map.of("sha",base)));
                        if(url.equals("/git/trees/"+baseTree+"?recursive=1")||url.equals("/git/trees/"+tree+"?recursive=1")){
                            boolean original=url.contains(baseTree);
                            var entries=new ArrayList<Map<String,String>>();
                            entries.add(Map.of("path",path,"mode","100644","type","blob","sha",original?blob:ControlGitHubScope.blobSha(next)));
                            if(original)entries.add(Map.of("path",OBSOLETE,"mode","100644","type","blob","sha",blob));
                            else entries.add(Map.of("path",ASSET,"mode","100644","type","blob","sha",ControlGitHubScope.blobSha(ASSET_TEXT)));
                            yield Map.of("sha",original?baseTree:tree,"truncated",false,"tree",entries);
                        }
                        throw new AssertionError(method+" "+url);
                    }
                };
                return mapper.valueToTree(response);
            }
        };
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);
        org.mockito.Mockito.when(github.available()).thenReturn(true);
        org.mockito.Mockito.when(railway.available()).thenReturn(false);
        org.mockito.Mockito.when(github.requireAutonomousBase(base)).thenAnswer(inv->publisher.requireAutonomousBase(base));
        org.mockito.Mockito.when(github.requireSceneBase(base,base,f.revision())).thenAnswer(inv->publisher.requireSceneBase(base,base,f.revision()));
        org.mockito.Mockito.when(github.immutableTree(base)).thenAnswer(inv->publisher.immutableTree(base));
        org.mockito.Mockito.when(github.readSceneSources(base,List.of(path))).thenAnswer(inv->{
            assertEquals(0,CALLS.get(),"Scene source must be loaded before the first paid model call");
            return publisher.readSceneSources(base,List.of(path));
        });
        org.mockito.Mockito.when(github.readSceneSources(base,List.of(OBSOLETE))).thenAnswer(inv->publisher.readSceneSources(base,List.of(OBSOLETE)));
        org.mockito.Mockito.when(github.publishAutonomous(id)).thenAnswer(inv->publisher.publishAutonomous(id));
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        jdbc.sql("insert into ai_gateway_budget_limit values ('GLOBAL','*',12000000),('PROVIDER','deepseek',12000000),('TASK','ENGINEERING/CONTROL_ENGINEERING',12000000) on conflict(kind,scope_key) do update set limit_micros=12000000").update();
        var input=new ControlAutonomousService.Input(id,"Rewrite the visual and add a Premium Asset",7,3000000,f.revision());
        String token=response(write(BASE+"/preview",input)).token();
        var start=Map.of("task",input,"token",token);
        mvc.perform(write(BASE+"/start",start)).andExpect(status().isPreconditionRequired());
        mvc.perform(write(BASE+"/start",start).header(AiGatewayCostConsent.HEADER,"3000000")).andExpect(status().isOk());
        assertEquals(0,CALLS.get());
        orchestration.runNext();
        mvc.perform(get(BASE+"/"+id).with(authentication(session(actor,"ROLE_DIRECTOR")))).andExpect(status().isOk())
            .andExpect(jsonPath("$.state").value("READY")).andExpect(jsonPath("$.commitSha").value(sha)).andExpect(jsonPath("$.usedCalls").value(6));
        assertEquals(6L,jdbc.sql("select count(*) from ai_engineering_step where run_id=:id and state='COMPLETE'").param("id",id).query(Long.class).single());
        assertEquals(List.of("/git/trees","/git/commits","/git/refs","/pulls"),writes);
        var feedback=publisher.autonomousFeedback(72,sha,branch);
        assertEquals(sha,feedback.deploymentCommit());
        assertEquals("failure",feedback.checks().getFirst().conclusion());
        evidenceSha.set(base);
        assertThrows(org.springframework.web.server.ResponseStatusException.class,()->publisher.autonomousFeedback(72,sha,branch));
        publisher.confirmSceneCandidate(f.revision(),base,base,72,sha,branch,jdbc.sql("select candidate_json from ai_engineering_run where id=:id").param("id",id).query(String.class).single());
        assertEquals(6,CALLS.get());
        // All fake calls cost exactly three micros. Admission of call six uses five
        // settled charges rather than the sum of five previous worst-case bounds.
        assertEquals(15L+jdbc.sql("select max_micros from ai_engineering_step where run_id=:id and seq=6")
                .param("id",id).query(Long.class).single(),
                jdbc.sql("select committed_micros from ai_engineering_run where id=:id").param("id",id).query(Long.class).single());
        org.mockito.Mockito.verify(github).readSceneSources(base,List.of(path));
        org.mockito.Mockito.verify(github).readSceneSources(base,List.of(OBSOLETE));
        assertEquals(0L,jdbc.sql("select count(*) from ai_engineering_release where run_id=:id").param("id",id).query(Long.class).single());
        org.mockito.Mockito.verify(railway,org.mockito.Mockito.never()).dispatch(org.mockito.ArgumentMatchers.any());
        var props=new LinkedHashMap<>(Map.of("sourceRevisionId",f.revision().toString(),"packageId",Shot04RevisionFixture.PACKAGE.toString(),
            "voiceTakeId",f.take().toString(),"audioSha256",f.audio(),"expectedSourceCommit",sha));
        assertTrue(matchesDraft(props));assertFalse(admitted(props));
        props.put("expectedSourceCommit",base);assertFalse(matchesDraft(props));assertFalse(admitted(props));props.put("expectedSourceCommit",sha);
        props.remove("sourceRevisionId");assertFalse(admitted(props));props.put("sourceRevisionId",f.revision().toString());
        assertEquals(f.locked(),jdbc.sql("select render_id from episode_director_shot_lock where package_id=:p and shot_key='SHOT04'").param("p",Shot04RevisionFixture.PACKAGE).query(UUID.class).single());
        jdbc.sql("update episode_package_voice_take set generated_alignment='{}' where id=:id").param("id",f.take()).update();
        assertFalse(matchesDraft(props));assertFalse(admitted(props));
        jdbc.sql("update episode_package_voice_take set generated_alignment='{\"fixture\":true}' where id=:id").param("id",f.take()).update();
        assertTrue(matchesDraft(props));assertFalse(admitted(props));
        // FIX03: exercise the real joined status query on PostgreSQL, not the mocked controller service.
        var realReleaseStatus=new ReviewedSceneReleaseService(jdbc,new org.springframework.jdbc.datasource.DataSourceTransactionManager(ds),github,railway,true);
        org.springframework.security.core.context.SecurityContextHolder.setContext(actorContext);
        try{
            var waiting=realReleaseStatus.status(id);
            assertEquals("AWAITING_APPROVAL",waiting.get("state"));
            // The read-only gate verifies the exact current draft before attempting the Railway API.
            org.mockito.Mockito.when(railway.available()).thenReturn(true);
            var wrongCommit=assertThrows(ReviewedSceneReleaseService.AdmissionRejected.class,
                ()->realReleaseStatus.preflight(id,"f".repeat(40)));
            assertEquals("RELEASE_COMMIT_IDENTITY",wrongCommit.code());
            var unknown=assertThrows(ReviewedSceneReleaseService.AdmissionRejected.class,
                ()->realReleaseStatus.preflight(UUID.randomUUID(),sha));
            assertEquals("RELEASE_DRAFT_CURRENT",unknown.code());
            org.mockito.Mockito.doThrow(new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT,"private upstream reason"))
                .when(github).confirmSceneCandidate(org.mockito.ArgumentMatchers.any(),org.mockito.ArgumentMatchers.anyString(),
                    org.mockito.ArgumentMatchers.anyString(),org.mockito.ArgumentMatchers.anyInt(),org.mockito.ArgumentMatchers.anyString(),
                    org.mockito.ArgumentMatchers.anyString(),org.mockito.ArgumentMatchers.anyString());
            var sourceDenied=assertThrows(ReviewedSceneReleaseService.AdmissionRejected.class,()->realReleaseStatus.preflight(id,sha));
            assertEquals("RELEASE_GITHUB_SOURCE",sourceDenied.code());
            assertFalse(sourceDenied.getMessage().contains("private upstream reason"));
            org.mockito.Mockito.doNothing().when(github).confirmSceneCandidate(org.mockito.ArgumentMatchers.any(),org.mockito.ArgumentMatchers.anyString(),
                    org.mockito.ArgumentMatchers.anyString(),org.mockito.ArgumentMatchers.anyInt(),org.mockito.ArgumentMatchers.anyString(),
                    org.mockito.ArgumentMatchers.anyString(),org.mockito.ArgumentMatchers.anyString());
            org.mockito.Mockito.when(railway.workerPreflight()).thenThrow(new IllegalStateException("private upstream reason"));
            var workerDenied=assertThrows(ReviewedSceneReleaseService.AdmissionRejected.class,()->realReleaseStatus.preflight(id,sha));
            assertEquals("RELEASE_WORKER_PREFLIGHT",workerDenied.code());
            org.mockito.Mockito.verify(railway,org.mockito.Mockito.never()).dispatchWorker(org.mockito.ArgumentMatchers.anyString());
            assertEquals(false,waiting.get("ready"));
        }finally{org.springframework.security.core.context.SecurityContextHolder.clearContext();}
        UUID release=UUID.randomUUID(),deployment=UUID.randomUUID(),render=UUID.randomUUID();
        jdbc.sql("""
            insert into director_scene_release(id,revision_id,run_id,actor_id,audit_id,commit_sha,previous_deployment_id,previous_commit,deployment_id,state)
            select :release,:revision,id,actor_id,audit_id,commit_sha,gen_random_uuid(),base_commit,:deployment,'PENDING'
            from ai_engineering_run where id=:run
            """).param("release",release).param("revision",f.revision()).param("deployment",deployment).param("run",id).update();
        org.springframework.security.core.context.SecurityContextHolder.setContext(actorContext);
        try{
            var pending=realReleaseStatus.status(id);
            assertEquals(release,pending.get("id"));
            assertEquals(sha,pending.get("commitSha"));
            assertEquals(deployment,pending.get("deploymentId"));
            assertEquals("PENDING",pending.get("state"));
            assertEquals(false,pending.get("ready"));
            var other=org.springframework.security.core.context.SecurityContextHolder.createEmptyContext();
            other.setAuthentication(session(UUID.randomUUID(),"ROLE_DIRECTOR"));
            org.springframework.security.core.context.SecurityContextHolder.setContext(other);
            var hidden=realReleaseStatus.status(id);
            assertEquals("AWAITING_APPROVAL",hidden.get("state"));
            assertFalse(hidden.containsKey("id"));
        }finally{org.springframework.security.core.context.SecurityContextHolder.clearContext();}
        var manifest=new LinkedHashMap<String,Object>(props);
        manifest.put("reviewedReleaseId",release.toString());manifest.put("directorCpuApproved",true);manifest.put("previewOnly",false);
        String payload=mapper.writeValueAsString(manifest);
        jdbc.sql("""
            insert into remotion_render(id,project_id,composition_id,render_key,engine_version,input_props,render_hash,profile,status,width,height,fps,duration_in_frames,progress)
            values(:id,'11111111-1111-1111-1111-111111111111','EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL','fixture','fixture',cast(:payload as jsonb),:hash,'REVIEW','QUEUED',1920,1080,30,600,0)
            """).param("id",render).param("payload",payload).param("hash",render.toString()).update();
        jdbc.sql("""
            insert into director_scene_render(render_id,release_id,revision_id,actor_id,audit_id,manifest)
            select :render,id,revision_id,actor_id,audit_id,cast(:payload as jsonb) from director_scene_release where id=:release
            """).param("render",render).param("payload",payload).param("release",release).update();
        assertFalse(reviewedAdmitted(render,payload));
        jdbc.sql("update director_scene_release set state='HEALTHY' where id=:id").param("id",release).update();
        jdbc.sql("""
            insert into episode_factory_worker_capability(worker_id,source_commit,bundled_scenes,build_checked,last_heartbeat_at,reviewed_release_protocol,railway_deployment_id)
            values('qa-reviewed',:sha,'["EP0072-SHOT04"]',true,now(),true,:deployment)
            """).param("sha",sha).param("deployment",deployment.toString()).update();
        assertTrue(reviewedAdmitted(render,payload));
        assertFalse(reviewedAdmitted(render,payload.replace(sha,base)));
        jdbc.sql("update episode_factory_worker_capability set last_heartbeat_at=now()-interval '3 minutes' where worker_id='qa-reviewed'").update();
        assertFalse(reviewedAdmitted(render,payload));
        jdbc.sql("delete from director_scene_render where render_id=:id").param("id",render).update();
        jdbc.sql("delete from remotion_render where id=:id").param("id",render).update();
        jdbc.sql("delete from episode_factory_worker_capability where worker_id='qa-reviewed'").update();
        jdbc.sql("delete from director_scene_release where id=:id").param("id",release).update();
        // A second SHOT cannot continue the first SHOT's draft. The same SHOT gets the exact draft as its base.
        UUID secondShot=UUID.randomUUID();
        jdbc.sql("""
            insert into episode_package_shot(id,package_id,shot_key,shot_index,title,original_narration,original_voice_direction,original_visual_story,editorial_seconds)
            values(:id,:p,'SHOT08',8,'Second visual','Fixture narration','Neutral','{}',15)
            """).param("id",secondShot).param("p",Shot04RevisionFixture.PACKAGE).update();
        UUID audit=jdbc.sql("select audit_id from ep0072_shot04_source_revision where id=:id").param("id",f.revision()).query(UUID.class).single();
        org.springframework.security.core.context.SecurityContextHolder.setContext(actorContext);
        try{
            var identity=DirectorIdentity.requireDirector();
            jdbc.sql("update episode_package_import set director_issuer=:iss,director_subject=:sub where id=:p")
                .param("iss",identity.issuer()).param("sub",identity.subject()).param("p",Shot04RevisionFixture.PACKAGE).update();
            assertThrows(org.springframework.web.server.ResponseStatusException.class,()->orchestration.forkScene(secondShot,f.revision(),audit));
            UUID continued=orchestration.forkScene(f.shot(),f.revision(),audit);
            UUID second=orchestration.forkScene(secondShot,null,audit);
            assertEquals(sha,orchestration.sceneRevisions(f.shot()).revisions().getFirst().baseCommit());
            assertEquals(ref,publisher.requireSceneBase(sha,base,continued));
            var history=orchestration.sceneHistory(continued,identity.auditName());
            assertEquals(1,history.size());
            assertEquals(sha,history.getFirst().commit());
            assertEquals("Rewrite the visual and add a Premium Asset",history.getFirst().request());
            assertTrue(orchestration.sceneHistory(second,identity.auditName()).isEmpty());
            assertTrue(orchestration.sceneHistory(continued,"other-actor").isEmpty());
            assertEquals(base,orchestration.sceneRevisions(secondShot).revisions().getFirst().baseCommit());
            jdbc.sql("delete from director_scene_revision where id in (:continued,:second)").param("continued",continued).param("second",second).update();
        }finally{org.springframework.security.core.context.SecurityContextHolder.clearContext();}
        jdbc.sql("delete from episode_package_shot where id=:id").param("id",secondShot).update();
        jdbc.sql("delete from episode_director_shot_lock where package_id=:p and shot_key='SHOT04'").param("p",Shot04RevisionFixture.PACKAGE).update();
        assertFalse(admitted(props));
        // Simulate a stopped, unpublished checkpoint using the exact candidate already
        // produced by the synthetic end-to-end run. No provider or publication replay.
        jdbc.sql("update ai_engineering_run set state='UNCERTAIN',phase='AI_REVIEW',publication_started=false,reviewed_sha=null,pr_number=null,commit_sha=null,branch=null where id=:id")
                .param("id",id).update();
        // FIX02: the old SHOT04 first-fork used legacy storage, not a generic scene row.
        // Restore only the synthetic fixture's lock to exercise its original snapshot.
        jdbc.sql("insert into episode_director_shot_lock(package_id,shot_key,render_id) values(:p,'SHOT04',:l)")
            .param("p",Shot04RevisionFixture.PACKAGE).param("l",f.locked()).update();
        jdbc.sql("update ai_engineering_run set expires_at=now()-interval '10 minutes' where id=:id").param("id",id).update();
        org.springframework.security.core.context.SecurityContextHolder.setContext(actorContext);
        try{
            var identity=DirectorIdentity.requireDirector();
            var legacy=RecoverySceneSnapshot.requireCurrent(jdbc,id,identity.auditName(),identity.issuer(),identity.subject());
            assertEquals("LEGACY",legacy.lineage());
            assertEquals(f.revision(),legacy.revision());
            assertEquals(f.shot(),legacy.shot());
            assertThrows(org.springframework.web.server.ResponseStatusException.class,()->RecoverySceneSnapshot.requireCurrent(jdbc,id,identity.auditName(),"wrong","wrong"));
            assertThrows(org.springframework.web.server.ResponseStatusException.class,()->RecoverySceneSnapshot.requireCurrent(jdbc,id,"wrong",identity.issuer(),identity.subject()));
            jdbc.sql("update episode_package_voice_take set generated_alignment='{}' where id=:id").param("id",f.take()).update();
            assertThrows(org.springframework.web.server.ResponseStatusException.class,()->RecoverySceneSnapshot.requireCurrent(jdbc,id,identity.auditName(),identity.issuer(),identity.subject()));
            jdbc.sql("update episode_package_voice_take set generated_alignment='{\"fixture\":true}' where id=:id").param("id",f.take()).update();
            assertEquals(legacy,RecoverySceneSnapshot.requireCurrent(jdbc,id,identity.auditName(),identity.issuer(),identity.subject()));
            // The identical historical run cannot be admitted through two competing lineages.
            UUID generic=UUID.randomUUID();
            jdbc.sql("""
                insert into director_scene_revision(id,shot_id,actor_id,audit_id,root_commit,base_commit,input_snapshot,run_id)
                values(:rev,:shot,:actor,:audit,:base,:base,cast(:snapshot as jsonb),:run)
                """).param("rev",generic).param("shot",f.shot()).param("actor",identity.auditName())
                .param("audit",legacy.audit()).param("base",base).param("snapshot",legacy.snapshot()).param("run",id).update();
            jdbc.sql("delete from ep0072_shot04_source_correction where run_id=:run").param("run",id).update();
            assertEquals("DIRECTOR",RecoverySceneSnapshot.requireCurrent(jdbc,id,identity.auditName(),identity.issuer(),identity.subject()).lineage());
            jdbc.sql("delete from director_scene_revision where id=:rev").param("rev",generic).update();
            jdbc.sql("insert into ep0072_shot04_source_correction(run_id,revision_id,scene_coding_approved) values(:run,:rev,true)")
                .param("run",id).param("rev",f.revision()).update();
        }finally{org.springframework.security.core.context.SecurityContextHolder.clearContext();}
        jdbc.sql("delete from episode_director_shot_lock where package_id=:p and shot_key='SHOT04'").param("p",Shot04RevisionFixture.PACKAGE).update();
        String recovery=BASE+"/"+id+"/recovery";
        mvc.perform(get(recovery).with(authentication(session(actor,"ROLE_VIEWER")))).andExpect(status().isForbidden());
        mvc.perform(get(recovery).with(authentication(session(UUID.randomUUID(),"ROLE_DIRECTOR")))).andExpect(status().isConflict());
        mvc.perform(get(recovery).with(authentication(session(actor,"ROLE_DIRECTOR"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.engineeringState").value("UNCERTAIN"))
                .andExpect(jsonPath("$.financialState").value("SETTLED"))
                .andExpect(jsonPath("$.settledMicros").value(18))
                .andExpect(jsonPath("$.outstandingBoundMicros").value(0))
                .andExpect(jsonPath("$.independentlyReviewed").value(false))
                .andExpect(jsonPath("$.candidate[0].path").value(path))
                .andExpect(jsonPath("$.candidate[0].content").value(next));
        // A missing reservation is conservatively counted at its full step bound.
        var lastCall=jdbc.sql("select call_id from ai_engineering_step where run_id=:id and seq=6").param("id",id).query(UUID.class).single();
        jdbc.sql("update ai_gateway_reservation set state='UNCERTAIN',held_micros=(select max_micros from ai_engineering_step where call_id=:call) where id=:call").param("call",lastCall).update();
        long outstanding=jdbc.sql("select max_micros from ai_engineering_step where call_id=:call").param("call",lastCall).query(Long.class).single();
        mvc.perform(get(recovery).with(authentication(session(actor,"ROLE_DIRECTOR"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.financialState").value("OUTSTANDING"))
                .andExpect(jsonPath("$.settledMicros").value(15))
                .andExpect(jsonPath("$.outstandingBoundMicros").value(outstanding));
        jdbc.sql("update ai_gateway_reservation set state='SETTLED',held_micros=3 where id=:call").param("call",lastCall).update();
        String digest=jdbc.sql("select candidate_sha from ai_engineering_run where id=:id").param("id",id).query(String.class).single();
        jdbc.sql("update ai_engineering_run set candidate_sha=:sha where id=:id").param("sha","0".repeat(64)).param("id",id).update();
        mvc.perform(get(recovery).with(authentication(session(actor,"ROLE_DIRECTOR")))).andExpect(status().isConflict());
        jdbc.sql("update ai_engineering_run set candidate_sha=:sha,state='BLOCKED' where id=:id").param("sha",digest).param("id",id).update();
        assertEquals(6,CALLS.get());
        jdbc.sql("delete from ep0072_shot04_source_correction where revision_id=:id").param("id",f.revision()).update();
        jdbc.sql("delete from ep0072_shot04_source_revision where id=:id").param("id",f.revision()).update();
        jdbc.sql("delete from episode_package_voice_choice where shot_id=:id").param("id",f.shot()).update();
        jdbc.sql("delete from episode_package_voice_take where shot_id=:id").param("id",f.shot()).update();
        jdbc.sql("delete from episode_package_shot_revision where shot_id=:id").param("id",f.shot()).update();
        jdbc.sql("delete from episode_package_shot where id=:id").param("id",f.shot()).update();
        jdbc.sql("delete from episode_package_import where id=:id").param("id",Shot04RevisionFixture.PACKAGE).update();
    }
    private boolean reviewedAdmitted(UUID render,String payload){
        return jdbc.sql("select director_scene_render_admitted(:id,cast(:payload as jsonb))").param("id",render).param("payload",payload).query(Boolean.class).single();
    }
    private boolean matchesDraft(Map<String,String> props) {
        return jdbc.sql("""
            select exists(select 1 from ep0072_shot04_renderable_revision v
                where v.id::text=:id and v.package_id::text=:package and v.voice_take_id::text=:take
                  and v.audio_sha=:audio and v.commit_sha=:sha)
            """).param("id",props.get("sourceRevisionId")).param("package",props.get("packageId"))
              .param("take",props.get("voiceTakeId")).param("audio",props.get("audioSha256"))
              .param("sha",props.get("expectedSourceCommit")).query(Boolean.class).single();
    }
    private boolean admitted(Map<String,String> props) throws Exception{
        return jdbc.sql("select ep0072_shot04_revision_admitted(cast(:props as jsonb))").param("props",mapper.writeValueAsString(props)).query(Boolean.class).single();
    }
    @Autowired DataSource ds;
    @Test void nativeChatForkAndHistoryAreBoundToTheActorEpisodeAndShot()throws Exception{
        var ep=UUID.randomUUID();var project=UUID.randomUUID();var audit=UUID.randomUUID();
        var shot="SHOT 01";
        var path="/api/v1/episodes/{episode}/shots/{shot}/scene-chat/revisions";
        var auth=authentication(session(actor,"ROLE_DIRECTOR"));
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);
        org.mockito.Mockito.when(github.available()).thenReturn(true);
        org.mockito.Mockito.when(workspace.writesEnabled()).thenReturn(true);
        org.mockito.Mockito.when(nativeDirector.directorOverview(ep)).thenReturn(Map.of(
            "shots",List.of(Map.of("shotKey",shot),Map.of("shotKey","SHOT 02")),
            "stages",List.of(Map.of("stageKey","SCRIPT","status","LOCKED","revision",1))));
        org.mockito.Mockito.when(memory.preflight(org.mockito.ArgumentMatchers.anyString(),org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.eq(ep))).thenReturn(Map.of("auditId",audit,"passed",true));
        jdbc.sql("insert into project(id,name,slug,status) values(:id,'fixture',:slug,'ACTIVE')").param("id",project).param("slug",project.toString()).update();
        jdbc.sql("insert into episode(id,project_id,episode_number,title,current_stage,status) values(:id,:project,'EP994','Fixture','VISUAL','DRAFT')")
            .param("id",ep).param("project",project).update();
        try {
            jdbc.sql("insert into production_stage(id,episode_id,stage_key,display_name,sequence_no,status,current_revision) values(gen_random_uuid(),:ep,'SCRIPT','Script',1,'LOCKED',1)")
                .param("ep",ep).update();
            jdbc.sql("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed) values(:id,:ep,'ALL','TEST',0,'[]',true)")
                .param("id",audit).param("ep",ep).update();
            mvc.perform(post(path,ep,shot).with(auth).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
            mvc.perform(get(path,ep,"SHOT 03").with(auth)).andExpect(status().isNotFound());
            var created=mvc.perform(post(path,ep,shot).with(auth).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andReturn().getResponse();
            var id=mapper.readTree(created.getContentAsString()).path("id").asText();
            assertFalse(id.isBlank());
            mvc.perform(get(path,ep,shot).with(auth)).andExpect(status().isOk()).andExpect(jsonPath("$.revisions[0].id").value(id))
                .andExpect(jsonPath("$.revisions[0].legacyRender").value(false));
            mvc.perform(get(path,ep,"SHOT 02").with(auth)).andExpect(status().isOk()).andExpect(jsonPath("$.revisions").isEmpty());
            mvc.perform(get(path,ep,shot).with(authentication(session(UUID.randomUUID(),"ROLE_DIRECTOR"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revisions").isEmpty());
            mvc.perform(post(path,ep,"SHOT 02").with(auth).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("parentRevisionId",id)))).andExpect(status().isConflict());
            var input=new ControlAutonomousService.Input(UUID.randomUUID(),"Refine the camera framing",5,3000000,UUID.fromString(id));
            assertEquals(ControlEngineeringService.BASE,response(write(BASE+"/preview",input)).n.path("baseCommit").asText());
            jdbc.sql("update production_stage set current_revision=2 where episode_id=:ep and stage_key='SCRIPT'").param("ep",ep).update();
            mvc.perform(write(BASE+"/preview",input)).andExpect(status().isConflict());
        } finally {
            jdbc.sql("delete from director_scene_revision where native_episode_id=:ep").param("ep",ep).update();
            jdbc.sql("delete from production_preflight_audit where episode_id=:ep").param("ep",ep).update();
            jdbc.sql("delete from production_stage where episode_id=:ep").param("ep",ep).update();
            jdbc.sql("delete from episode where id=:ep").param("ep",ep).update();
            jdbc.sql("delete from project where id=:project").param("project",project).update();
        }
    }

    @Test void studioNativeToolsUseOneGrantAndPersistOwnerScopedResults()throws Exception{
        studio=true;
        String base=ControlEngineeringService.BASE,previous=UUID.randomUUID().toString();
        org.mockito.Mockito.when(railway.studioPreflight(base)).thenReturn(new ControlRailwayProduction.Live(previous,base));
        org.mockito.Mockito.when(railway.available()).thenReturn(true);
        org.mockito.Mockito.when(railway.target()).thenReturn("local-production");
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);
        org.mockito.Mockito.when(github.available()).thenReturn(true);
        org.mockito.Mockito.when(github.pinnedTree(base)).thenReturn(Map.of(PATH,"100644:blob:"+BLOB));
        org.mockito.Mockito.when(github.readSources(base,List.of(PATH))).thenReturn(List.of(new ControlGitHubService.SourceFile(PATH,BLOB,ORIGINAL)));
        org.mockito.Mockito.when(memory.projectRules("VISUAL")).thenReturn(List.of(Map.of("id",UUID.randomUUID(),"scope","VISUAL",
            "type","CORRECTION","severity","REQUIRED","content","Synthetic visual rule")));
        org.mockito.Mockito.when(universal.previewStudioPatch(org.mockito.ArgumentMatchers.eq(STUDIO_REVISION),
                org.mockito.ArgumentMatchers.anyString(),org.mockito.ArgumentMatchers.eq(STUDIO_VERSION),org.mockito.ArgumentMatchers.any()))
            .thenReturn(Map.of("status","REJECTED","code","SYNTHETIC_RENDERER_DIAGNOSTIC","persisted",false,"renderAuthorized",false));
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        UUID id=UUID.randomUUID();
        var input=new ControlAutonomousService.Input(id,StudioAgent.PREFIX+"Inspect the source and visual rules",3,950000);
        var preview=response(write(BASE+"/preview",input));
        assertTrue(preview.n().path("permissions").asText().contains("DeepSeek Flash only"));
        var start=Map.of("task",input,"token",preview.token());
        mvc.perform(write(BASE+"/start",start)).andExpect(status().isPreconditionRequired());
        mvc.perform(write(BASE+"/start",start).header(AiGatewayCostConsent.HEADER,"950000")).andExpect(status().isOk());
        mvc.perform(write(BASE+"/start",start).header(AiGatewayCostConsent.HEADER,"950000")).andExpect(status().isConflict());
        assertEquals(0,CALLS.get());
        orchestration.runNext();
        mvc.perform(get(BASE+"/"+id).with(authentication(session(actor,"ROLE_DIRECTOR")))).andExpect(status().isOk())
            .andExpect(jsonPath("$.state").value("READY")).andExpect(jsonPath("$.phase").value("STUDIO_COMPLETE"))
            .andExpect(jsonPath("$.usedCalls").value(3)).andExpect(jsonPath("$.steps[0].tools[0]").value("find_sources"))
            .andExpect(jsonPath("$.steps[1].tools[0]").value("read_source")).andExpect(jsonPath("$.steps[1].tools[1]").value("production_memory"))
            .andExpect(jsonPath("$.steps[1].tools[2]").value("validate_scene_patch"))
            .andExpect(jsonPath("$.summary").value("Pinned source and approved project context inspected."))
            .andExpect(jsonPath("$.releases").isEmpty());
        mvc.perform(get(BASE+"/"+id).with(authentication(session(UUID.randomUUID(),"ROLE_DIRECTOR")))).andExpect(status().isConflict());
        assertEquals(3,CALLS.get());
        org.mockito.Mockito.verify(railway,org.mockito.Mockito.atLeastOnce()).studioPreflight(base);
        org.mockito.Mockito.verify(railway,org.mockito.Mockito.never()).preflight(base);
        assertEquals(3L,jdbc.sql("""
            select count(*) from ai_engineering_step s join ai_gateway_reservation b on b.id=s.call_id
            where s.run_id=:id and s.state='COMPLETE' and s.result_sha=encode(sha256(convert_to(s.result_json,'UTF8')),'hex')
              and b.state='SETTLED' and b.held_micros=3
            """).param("id",id).query(Long.class).single());
        assertTrue(jdbc.sql("select committed_micros<=max_micros from ai_engineering_run where id=:id").param("id",id).query(Boolean.class).single());
        org.mockito.Mockito.verify(github,org.mockito.Mockito.never()).publishAutonomous(org.mockito.ArgumentMatchers.any());
        org.mockito.Mockito.verify(railway,org.mockito.Mockito.never()).dispatch(org.mockito.ArgumentMatchers.any());
        orchestration.runNext();assertEquals(3,CALLS.get());

        // Test-only state transition: reuse the three confirmed synthetic settlements to
        // exercise draft persistence and owner/source/financial fences without another model call.
        String owner=jdbc.sql("select actor_id from ai_engineering_run where id=:id").param("id",id).query(String.class).single();
        jdbc.sql("update ai_engineering_run set state='RUNNING' where id=:id").param("id",id).update();
        var draft=List.of(new ControlAutonomousPolicy.Change("frontend",PATH,"body { min-width: 0; }",BLOB));
        org.mockito.Mockito.verify(universal).previewStudioPatch(org.mockito.ArgumentMatchers.eq(STUDIO_REVISION),
            org.mockito.ArgumentMatchers.eq(owner),org.mockito.ArgumentMatchers.eq(STUDIO_VERSION),org.mockito.ArgumentMatchers.any());
        assertFalse(StudioDraftStore.save(jdbc,id,"another-owner",base,draft));
        assertTrue(StudioDraftStore.save(jdbc,id,owner,base,draft));
        assertFalse(jdbc.sql("select reviewed_sha is not null from ai_engineering_run where id=:id").param("id",id).query(Boolean.class).single());
        assertThrows(IllegalArgumentException.class,()->StudioDraftStore.load(jdbc,id,owner,base));
        jdbc.sql("update ai_engineering_run set state='BLOCKED' where id=:id").param("id",id).update();
        assertEquals(draft,StudioDraftStore.load(jdbc,id,owner,base));
        assertThrows(IllegalArgumentException.class,()->StudioDraftStore.load(jdbc,id,"another-owner",base));
        assertThrows(IllegalArgumentException.class,()->StudioDraftStore.load(jdbc,id,owner,"f".repeat(40)));
        jdbc.sql("update ai_engineering_run set state='UNCERTAIN' where id=:id").param("id",id).update();
        assertThrows(IllegalArgumentException.class,()->StudioDraftStore.load(jdbc,id,owner,base));
        jdbc.sql("update ai_engineering_run set state='BLOCKED' where id=:id").param("id",id).update();
        jdbc.sql("update ai_engineering_step set state='UNCERTAIN' where run_id=:id and seq=1").param("id",id).update();
        assertThrows(IllegalArgumentException.class,()->StudioDraftStore.load(jdbc,id,owner,base));
        jdbc.sql("update ai_engineering_step set state='COMPLETE' where run_id=:id and seq=1").param("id",id).update();
        jdbc.sql("update ai_engineering_run set candidate_sha=:digest where id=:id").param("digest","f".repeat(64)).param("id",id).update();
        assertThrows(IllegalArgumentException.class,()->StudioDraftStore.load(jdbc,id,owner,base));
        assertEquals(3,CALLS.get());
    }

    @Test void studioCorrectsOneSettledInvalidBatchWithoutDispatchOrNewGrant()throws Exception{
        studioCorrection=true;
        String base=ControlEngineeringService.BASE;
        org.mockito.Mockito.when(railway.studioPreflight(base)).thenReturn(new ControlRailwayProduction.Live(UUID.randomUUID().toString(),base));
        org.mockito.Mockito.when(railway.available()).thenReturn(true);
        org.mockito.Mockito.when(railway.target()).thenReturn("local-production");
        org.mockito.Mockito.when(engineering.available()).thenReturn(true);
        org.mockito.Mockito.when(github.available()).thenReturn(true);
        org.mockito.Mockito.when(github.pinnedTree(base)).thenReturn(Map.of(PATH,"100644:blob:"+BLOB));
        org.mockito.Mockito.when(github.readSources(base,List.of(PATH))).thenReturn(List.of(new ControlGitHubService.SourceFile(PATH,BLOB,ORIGINAL)));
        jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
        UUID id=UUID.randomUUID();
        var input=new ControlAutonomousService.Input(id,StudioAgent.PREFIX+"Inspect the source",3,950000);
        var preview=response(write(BASE+"/preview",input));
        mvc.perform(write(BASE+"/start",Map.of("task",input,"token",preview.token())).header(AiGatewayCostConsent.HEADER,"950000")).andExpect(status().isOk());
        orchestration.runNext();
        mvc.perform(get(BASE+"/"+id).with(authentication(session(actor,"ROLE_DIRECTOR")))).andExpect(status().isOk())
            .andExpect(jsonPath("$.state").value("READY")).andExpect(jsonPath("$.usedCalls").value(3))
            .andExpect(jsonPath("$.summary").value("Verified source after bounded correction."));
        assertEquals(3,CALLS.get());
        assertEquals(3,jdbc.sql("select count(*) from universal_scene_settled_step where run_id=:run").param("run",id).query(Integer.class).single());
        assertTrue(jdbc.sql("select result_json from ai_engineering_step where run_id=:run and seq=1").param("run",id).query(String.class).single().contains(StudioAgent.INVALID_BATCH_CODE));
        org.mockito.Mockito.verify(github,org.mockito.Mockito.times(1)).readSources(base,List.of(PATH));
        org.mockito.Mockito.verify(github,org.mockito.Mockito.never()).publishAutonomous(org.mockito.ArgumentMatchers.any());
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
