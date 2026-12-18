package com.architecturalthinking.mediaos.ai;

import com.architecturalthinking.mediaos.system.*;
import com.architecturalthinking.mediaos.workflow.*;
import com.architecturalthinking.mediaos.director.EpisodeBuildAgentClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.security.*;
import java.util.*;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:5432/media_os")
@SpringBootTest(classes=GatewayHttpAcceptanceTest.App.class,webEnvironment=SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@TestPropertySource(properties={
 "spring.datasource.url=${CI_POSTGRES_URL}","spring.datasource.username=media_os","spring.datasource.password=media_os",
 "spring.jpa.hibernate.ddl-auto=none","spring.session.jdbc.initialize-schema=never",
 "mediaos.local-auth.enabled=true","mediaos.director-security.enabled=false","mediaos.google-auth.enabled=false",
 "mediaos.ai.billing-reconciliation.enabled=true","mediaos.episode-research.enabled=true"
})
class GatewayHttpAcceptanceTest {
    @Configuration @EnableAutoConfiguration(exclude={HibernateJpaAutoConfiguration.class,JpaRepositoriesAutoConfiguration.class})
    @Import({LocalDirectorSecurityConfiguration.class,GlobalCreationPreflightFilter.class,BillingReconciliationController.class,
        EpisodeResearchAgentController.class,EpisodeResearchAgentService.class,PreviewAuthorizationService.class})
    static class App {}
    private static final KeyPair SIGNER=key();
    private static KeyPair key(){try{return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();}catch(Exception e){throw new IllegalStateException(e);}}
    @DynamicPropertySource static void signer(DynamicPropertyRegistry props) throws Exception {
        byte[] key=SIGNER.getPublic().getEncoded();
        String fingerprint=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key));
        props.add("mediaos.ai.billing-reconciliation.public-key",()->Base64.getEncoder().encodeToString(key));
        props.add("mediaos.ai.billing-reconciliation.public-key-sha256",()->fingerprint);
    }
    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;
    @Autowired ObjectMapper mapper;
    @MockitoBean ProductionMemoryService memory;
    @MockitoBean EpisodeWorkspaceService workspace;
    @MockitoBean EpisodeLearningService learning;
    @MockitoBean ShotPromptContextService firstPass;
    @MockitoBean EpisodeBuildAgentClient ai;
    @MockitoBean AiRuntimePolicyService paid;
    private final UUID director=UUID.randomUUID();
    private final UUID episode=UUID.randomUUID();
    private final UUID audit=UUID.randomUUID();

    private UsernamePasswordAuthenticationToken session(String role) {
        return new UsernamePasswordAuthenticationToken(new LocalDirectorPrincipal(director,"synthetic"),null,List.of(new SimpleGrantedAuthority(role)));
    }
    @BeforeEach void setup(){
        when(memory.preflight(anyString(),anyString(),any())).thenReturn(Map.of("auditId",audit));
    }

    @Test void billingRejectsCsrfViewerInvalidSignatureAndWrongScopeThenReconcilesSignedReceipt() throws Exception {
        UUID id=UUID.randomUUID();
        jdbc.sql("""
            insert into ai_gateway_reservation(id,principal_id,episode_id,task_id,approval_id,provider,held_micros,state)
            values(:id,'synthetic',:ep,'test',:approval,'deepseek',10,'UNCERTAIN')
            """).param("id",id).param("ep",episode.toString()).param("approval",UUID.randomUUID().toString()).update();
        Instant time=Instant.now().minusSeconds(1);
        var unsigned=new SignedBillingEvidence.Receipt(id,"fake-"+id,4,time,"");
        var signature=Signature.getInstance("Ed25519");signature.initSign(SIGNER.getPrivate());signature.update(SignedBillingEvidence.canonical(unsigned));
        var receipt=new SignedBillingEvidence.Receipt(id,unsigned.evidenceId(),4,time,Base64.getEncoder().encodeToString(signature.sign()));
        String path="/api/v1/system/ai-billing/reconcile",body=mapper.writeValueAsString(receipt);
        mvc.perform(post(path).with(authentication(session("ROLE_DIRECTOR"))).header("X-MediaOS-Reservation-Id",id).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden());
        mvc.perform(post(path).with(authentication(session("ROLE_VIEWER"))).with(csrf()).header("X-MediaOS-Reservation-Id",id).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden());
        mvc.perform(post(path).with(authentication(session("ROLE_DIRECTOR"))).with(csrf()).header("X-MediaOS-Reservation-Id",id)
            .header("X-MediaOS-Episode-Id",UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isConflict());
        mvc.perform(post(path).with(authentication(session("ROLE_DIRECTOR"))).with(csrf()).header("X-MediaOS-Reservation-Id",id)
            .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(unsigned))).andExpect(status().isBadRequest());
        assertEquals("UNCERTAIN",jdbc.sql("select state from ai_gateway_reservation where id=:id").param("id",id).query(String.class).single());
        mvc.perform(post(path).with(authentication(session("ROLE_DIRECTOR"))).with(csrf()).header("X-MediaOS-Reservation-Id",id)
            .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SETTLED"));
        assertEquals(4L,jdbc.sql("select held_micros from ai_gateway_reservation where id=:id").param("id",id).query(Long.class).single());
        verify(memory,atLeastOnce()).preflight(anyString(),anyString(),eq(episode));
    }

    @Test void streamingRequiresSecurityPreflightPreviewAndCapAndNeverRetriesAfterCommittedFailure() throws Exception {
        String base="/api/v1/episodes/"+episode+"/research";
        String body="{\"expectedRevision\":0}";
        when(workspace.writesEnabled()).thenReturn(true);
        when(workspace.episode(episode)).thenReturn(Map.of("title","Synthetic"));
        when(workspace.brief(episode)).thenReturn(Map.of("brief","Explain a failure","sources","reference","revision",1));
        when(workspace.context(episode,"ALL")).thenReturn(Map.of("stages",List.of(Map.of("stageKey","RESEARCH","revision",0,"status","DRAFT"))));
        when(firstPass.prepareForStage(eq(episode),eq("TRUTH"),eq("RESEARCH"),anyString(),anyString()))
            .thenReturn(new ShotPromptContextService.PreparedPrompt("rules","hash","v1",1,0,5,List.of()));
        when(ai.configured()).thenReturn(true);when(ai.gatewayEnabled()).thenReturn(true);
        when(ai.model()).thenReturn("deepseek-v4-pro");when(ai.gatewayMaxChargeMicros()).thenReturn(100L);
        when(ai.gatewayPreviewBinding()).thenReturn("|GATEWAY_MODEL=deepseek-v4-pro|MAX_CHARGE_MICROS=100");
        when(paid.paidAiEnabled()).thenReturn(true);when(paid.beginCall(anyString(),anyString(),anyString(),anyInt())).thenAnswer(i->UUID.randomUUID());
        when(ai.auditTruthForEpisode(eq(episode),anyMap(),anyString())).thenAnswer(i->{
            GatewayProgress.accept(new UniversalAiGateway.TextDelta("unvalidated private text"));
            throw new IllegalStateException("simulated upstream disconnect");
        });
        mvc.perform(post(base+"/run").with(authentication(session("ROLE_VIEWER"))).with(csrf()).header("X-MediaOS-Stream","progress")
            .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        when(memory.preflight(anyString(),anyString(),eq(episode))).thenThrow(new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,"blocked test"));
        mvc.perform(post(base+"/run").with(authentication(session("ROLE_DIRECTOR"))).with(csrf()).header("X-MediaOS-Stream","progress")
            .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isConflict());
        doReturn(Map.of("auditId",audit)).when(memory).preflight(anyString(),anyString(),eq(episode));
        String preview=mvc.perform(post(base+"/preview").with(authentication(session("ROLE_DIRECTOR"))).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token=mapper.readTree(preview).get("authorizationToken").asText();
        mvc.perform(post(base+"/run").with(authentication(session("ROLE_DIRECTOR"))).with(csrf()).header("X-MediaOS-Stream","progress")
            .header("X-MediaOS-Preview-Authorization",token).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isPreconditionRequired());
        mvc.perform(post(base+"/run").with(authentication(session("ROLE_DIRECTOR"))).with(csrf()).header("X-MediaOS-Stream","progress")
            .header(AiGatewayCostConsent.HEADER,"100").header("X-MediaOS-Preview-Authorization",UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadGateway());
        verify(ai,never()).auditTruthForEpisode(any(),anyMap(),anyString());
        String stream=mvc.perform(post(base+"/run").with(authentication(session("ROLE_DIRECTOR"))).with(csrf()).header("X-MediaOS-Stream","progress")
            .header(AiGatewayCostConsent.HEADER,"100").header("X-MediaOS-Preview-Authorization",token).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(stream.contains("event: progress"));assertTrue(stream.contains("event: error"));assertFalse(stream.contains("unvalidated private text"));
        mvc.perform(post(base+"/run").with(authentication(session("ROLE_DIRECTOR"))).with(csrf()).header("X-MediaOS-Stream","progress")
            .header(AiGatewayCostConsent.HEADER,"100").header("X-MediaOS-Preview-Authorization",token).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadGateway());
        verify(ai,times(1)).auditTruthForEpisode(any(),anyMap(),anyString());
        assertFalse(GatewayProgress.active());
    }
}
