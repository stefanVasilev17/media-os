package com.architecturalthinking.mediaos.ai;

import com.architecturalthinking.mediaos.MediaOsApplication;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named="EXEC006_DB_CHECK", matches="isolated")
@SpringBootTest(classes={MediaOsApplication.class,Exec006MockApplication.class},properties={
        "spring.datasource.url=jdbc:postgresql://127.0.0.1:55449/mediaos_exec006",
        "spring.datasource.username=media_os", "spring.datasource.password=media_os",
        "mediaos.google-auth.enabled=true", "mediaos.local-auth.enabled=false", "mediaos.director-security.enabled=false",
        "mediaos.google-auth.client-id=exec006.apps.googleusercontent.com", "mediaos.google-auth.client-secret=fixture-only",
        "mediaos.google-auth.allowed-email=owner@example.invalid", "mediaos.episodes.writes-enabled=true",
        "mediaos.ai.shot-revision-gateway.enabled=true", "mediaos.ai.director-gateway.input-micros-per-million=300000",
        "mediaos.ai.director-gateway.output-micros-per-million=1200000", "mediaos.ai.director-gateway.max-charge-micros=40000",
        "mediaos.ai.control-engineering.ongoing-enabled=true", "mediaos.ai.control-engineering.source-base=946acf941c4aef285eebb0dbc21faf8d98ed5c6f",
        "DEEPSEEK_API_KEY=fixture-no-charge", "OPENAI_API_KEY=", "spring.jpa.hibernate.ddl-auto=none"})
@AutoConfigureMockMvc
class Exec006ShotGatewayPostgresTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;
    @Autowired ObjectMapper mapper;

    @Test void googleDirectorChatPersistsFirstShotAndFeedbackWhileEngineeringCoexists() throws Exception {
        UUID episode=UUID.randomUUID(), trial=UUID.randomUUID();
        String subject="owner-"+episode;
        var owner=google(subject,true);
        String url="/api/v1/episodes/"+episode+"/shot-revisions/SHOT 01";
        String p=url+"/ai/preview", r=url+"/ai/run";
        String create="{\"expectedRevision\":0,\"message\":\"Create the first fixture wall\",\"aiEnabled\":true}";
        String feedback="{\"expectedRevision\":1,\"message\":\"Replace the blue wall with an amber cylinder\",\"aiEnabled\":true}";
        String engineering="/api/v1/control/development/tasks";
        boolean paid=jdbc.sql("select paid_ai_enabled from ai_runtime_policy where id=1").query(Boolean.class).single();
        try {
            jdbc.sql("update ai_runtime_policy set paid_ai_enabled=false where id=1").update();
            jdbc.sql("""
                insert into episode(id,project_id,episode_number,title,current_stage,status)
                select :id,existing.project_id,'EP'||slot,'Local Task 1 fixture','VISUAL','DRAFT'
                from episode existing cross join generate_series(901,908) slot
                where existing.episode_number='EP001' and not exists(
                    select 1 from episode used where used.project_id=existing.project_id and used.episode_number='EP'||slot)
                order by slot limit 1
                """).param("id",episode).update();
            jdbc.sql("""
                insert into episode_workspace_event(id,episode_id,event_type,note,actor_issuer,actor_subject)
                values(gen_random_uuid(),:episode,'EPISODE_CREATED','Task 1 fixture','https://accounts.google.com',:actor)
                """).param("episode",episode).param("actor",subject).update();
            seedStage(episode,"RESEARCH",10,"{\"summary\":\"Synthetic Task 1 input\"}");
            seedStage(episode,"SCRIPT",20,"{\"timeline\":[{\"shotKey\":\"SHOT 01\",\"narration\":\"A wall marks the boundary.\",\"sectionTitle\":\"Fixture\",\"startSecond\":0,\"endSecond\":2}]}");
            seedStage(episode,"SCENE",30,"{\"shots\":[{\"shotKey\":\"SHOT 01\",\"visualPlanMarkdown\":\"Show the fixture boundary using native geometry.\"}]}");
            jdbc.sql("""
                insert into ai_gateway_reservation(id,principal_id,episode_id,task_id,approval_id,provider,held_micros,state)
                values(:id,'trial-fixture','ENGINEERING','CONTROL_ENGINEERING_TRIAL',:approval,'deepseek',307200,'UNCERTAIN')
                """).param("id",trial).param("approval",trial.toString()).update();
            mvc.perform(post(p).with(csrf()).contentType("application/json").content(create)).andExpect(status().isUnauthorized());
            mvc.perform(post(p).with(owner).contentType("application/json").content(create)).andExpect(status().isForbidden());
            send(p,create,google(subject,false),null,null,401);
            send(p,create,google("other-director",true),null,null,404);
            send(p,create,owner,null,null,409);
            jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
            var preview=send(p,create,owner,null,null,200);
            assertEquals("deepseek-flash",preview.path("model").asText());
            assertEquals(1,preview.path("visualPlanRevision").asInt());
            assertTrue(preview.path("zeroTokenPreview").asBoolean());
            String token=preview.path("authorizationToken").asText(), max=preview.path("maxChargeMicros").asText();
            assertEquals("35400",max);
            send(r,create,owner,token,null,428);
            send(r,create,owner,token,"1",428);
            send(r,create.replace("first fixture wall","changed fixture"),owner,token,max,409);
            assertEquals(0,count(episode));
            var first=send(r,create,owner,token,max,200);
            assertTrue(first.path("writesEnabled").asBoolean());
            assertTrue(first.path("aiConfigured").asBoolean());
            assertEquals(1,first.path("draft").path("revision").asInt());
            assertEquals("A blue wall marks the fixture boundary.",first.path("draft").path("narration").asText());
            send(r,create,owner,token,max,409);
            var task=send(engineering,"{\"instruction\":\"Summarize the fixture for this local test.\"}",owner,null,null,200).path("taskId").asText();
            var ep=send(engineering+"/"+task+"/model/preview","{}",owner,null,null,200);
            String approval=ep.path("token").asText();
            String body=mapper.writeValueAsString(Map.of("token",approval));
            send(engineering+"/"+task+"/model/start",body,owner,null,"1",428);
            var report=send(engineering+"/"+task+"/model/start",body,owner,null,ep.path("maxChargeMicros").asText(),200);
            assertTrue(report.path("resultJson").asText().contains("Synthetic guidance only."));
            var second=send(p,feedback,owner,null,null,200);
            var revised=send(r,feedback,owner,second.path("authorizationToken").asText(),max,200);
            assertEquals(2,revised.path("draft").path("revision").asInt());
            assertTrue(revised.path("draft").path("visualDirection").asText().contains("cylinder"));
            assertEquals("DEEPSEEK",revised.path("messages").get(0).path("source").asText());
            assertEquals(2,count(episode));
            assertEquals(2,jdbc.sql("""
                    select count(*) from ai_gateway_reservation r join ai_call_ledger c on c.id=r.id
                    where r.episode_id=:ep and r.state='SETTLED' and r.held_micros=660
                      and c.input_tokens=1200 and c.output_tokens=250 and c.total_tokens=1450
                    """)
                    .param("ep",episode.toString()).query(Integer.class).single());
            assertEquals(307200,jdbc.sql("select held_micros from ai_gateway_reservation where id=:id and state='UNCERTAIN'")
                    .param("id",trial).query(Integer.class).single());
            assertEquals(660,jdbc.sql("select held_micros from ai_gateway_reservation where id=:id and state='SETTLED'")
                    .param("id",UUID.fromString(report.path("callId").asText())).query(Integer.class).single());
            String failure="{\"expectedRevision\":2,\"message\":\"Simulate provider timeout\",\"aiEnabled\":true}";
            var failed=send(p,failure,owner,null,null,200);
            String failedToken=failed.path("authorizationToken").asText();
            send(r,failure,owner,failedToken,max,502);
            send(r,failure,owner,failedToken,max,409);
            assertEquals(35400,jdbc.sql("select held_micros from ai_gateway_reservation where approval_id=:approval and state='UNCERTAIN'")
                    .param("approval",failedToken).query(Integer.class).single());
            assertEquals(3,count(episode));
            var saved=mapper.readTree(mvc.perform(get(url).with(owner)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
            assertEquals(2,saved.path("draft").path("revision").asInt());
            assertEquals(4,saved.path("messages").size());
        } finally {
            // Leave acceptance data for audit in the explicitly isolated test database.
            jdbc.sql("update ai_runtime_policy set paid_ai_enabled=:paid where id=1").param("paid",paid).update();
        }
    }

    private int count(UUID episode) {
        return jdbc.sql("select count(*) from ai_gateway_reservation where episode_id=:ep")
                .param("ep",episode.toString()).query(Integer.class).single();
    }
    private void seedStage(UUID episode,String stage,int sequence,String artifact) {
        jdbc.sql("""
            insert into production_stage(id,episode_id,stage_key,display_name,sequence_no,status,current_revision,locked_at,artifact)
            values(gen_random_uuid(),:ep,:stage,:stage,:seq,'LOCKED',1,now(),cast(:artifact as jsonb))
            """).param("ep",episode).param("stage",stage).param("seq",sequence).param("artifact",artifact).update();
    }
    private JsonNode send(String path,String body,RequestPostProcessor actor,String token,String max,int expected) throws Exception {
        MockHttpServletRequestBuilder b=post(path).with(actor).with(csrf()).contentType("application/json").content(body);
        if (token!=null) b.header("X-MediaOS-Preview-Authorization",token);
        if (max!=null) b.header("X-MediaOS-AI-Max-Charge-Micros",max);
        return mapper.readTree(mvc.perform(b).andExpect(status().is(expected)).andReturn().getResponse().getContentAsByteArray());
    }
    private static RequestPostProcessor google(String subject,boolean verified) {
        return oidcLogin().clientRegistration(ClientRegistration.withRegistrationId("google").clientId("exec006")
                .clientSecret("fixture-only").authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}").authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                .tokenUri("https://oauth2.googleapis.com/token").build())
                .authorities(new SimpleGrantedAuthority("ROLE_DIRECTOR"))
                .idToken(t->t.claim("iss","https://accounts.google.com").subject(subject).audience(List.of("exec006.apps.googleusercontent.com"))
                    .claim("email","owner@example.invalid").claim("email_verified",verified));
    }
}
