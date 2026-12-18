package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.director.EpisodeBuildAgentClient;
import com.architecturalthinking.mediaos.system.AiRuntimePolicyService;
import com.architecturalthinking.mediaos.system.PreviewAuthorizationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EpisodeResearchAgentServiceTest {
    private final EpisodeWorkspaceService workspace = mock(EpisodeWorkspaceService.class);
    private final EpisodeLearningService learning = mock(EpisodeLearningService.class);
    private final EpisodeBuildAgentClient ai = mock(EpisodeBuildAgentClient.class);
    private final ShotPromptContextService firstPass = mock(ShotPromptContextService.class);
    private final AiRuntimePolicyService paid = mock(AiRuntimePolicyService.class);
    private final PreviewAuthorizationService tokens = mock(PreviewAuthorizationService.class);

    private EpisodeResearchAgentService agent(boolean enabled) {
        return new EpisodeResearchAgentService(workspace,learning,ai,firstPass,paid,tokens,
                new ObjectMapper(),enabled);
    }

    @Test
    void researchGenerationFailsClosedUntilFeatureIsEnabled() {
        UUID ep3=UUID.randomUUID();
        assertThrows(ResponseStatusException.class, () -> agent(false).preview(ep3,0));
        verifyNoInteractions(ai,paid,tokens);
    }

    @Test
    void episodeOneIsNeverUsedForScopedResearch() {
        assertThrows(ResponseStatusException.class, () ->
                agent(true).preview(ProductionOverviewService.EPISODE_ID,0));
        verifyNoInteractions(ai,paid,tokens);
    }

    @Test
    void briefValidationRejectsEmptyIdeaOrOversizedReferences() {
        assertThrows(ResponseStatusException.class,() ->
                EpisodeWorkspaceService.validatedBrief("short"));
        assertEquals("Explain Redis failures and recovery",
                EpisodeWorkspaceService.validatedBrief(" Explain Redis failures and recovery "));
        assertThrows(ResponseStatusException.class,() ->
                EpisodeWorkspaceService.validatedSources("x".repeat(12001)));
    }

    @Test
    void researchSourcesArePreservedAsUnverifiedDirectorLeads() {
        var truth = new EpisodeBuildAgentClient.TruthAudit(
                "Redis access fails before the login can complete.",
                "Application and cache","User","Auth Service",
                List.of("User","Auth Service","Redis"),
                List.of("Cache reachable?"),List.of("Session restore"),
                List.of("Session cache"),List.of("Redis"),List.of(
                    "User requests a session","Auth checks the cache","Cache times out"),
                List.of(),List.of("Error response"),List.of("Login delay"),
                List.of("Cache vendor implementation"),List.of("Cache is a dependency"),
                List.of("Payments"),List.of("Verify timeout policy"),
                List.of("Distinguish cache failure from credential failure"),0.6
        );
        UUID episode=UUID.randomUUID();
        var ready=new EpisodeResearchAgentService.Prepared(
                Map.of("id", episode),"Why Redis Fails","Explain Redis failure",
                "https://redis.io/docs/latest/",
                1,"fingerprint","Mandatory first-pass rules text",3,"payload",List.of(),
                List.of("https://redis.io/docs/latest/"));
        Map<String,Object> artifact=EpisodeResearchAgentService.researchArtifact(truth,ready);
        assertEquals("DIRECTOR_SUPPLIED_UNVERIFIED",artifact.get("technicalSourcesStatus"));
        assertEquals(1, ((List<?>)artifact.get("technicalSources")).size());
        assertEquals("Why Redis Fails",artifact.get("centralQuestion"));
        assertEquals(3,((List<?>)artifact.get("truthMap")).size());
        assertEquals(1,artifact.get("sourceBriefRevision"));
    }

    @Test
    void billedUsageSurvivesInvalidResearchResponse() {
        UUID episode=UUID.randomUUID(), call=UUID.randomUUID();
        when(workspace.writesEnabled()).thenReturn(true);
        when(workspace.episode(episode)).thenReturn(Map.of("title","Synthetic"));
        when(workspace.brief(episode)).thenReturn(Map.of("brief","Explain a failure","sources","reference","revision",1));
        when(workspace.context(episode,"ALL")).thenReturn(Map.of("stages",List.of(Map.of("stageKey","RESEARCH","revision",0,"status","DRAFT"))));
        when(firstPass.prepareForStage(eq(episode),eq("TRUTH"),eq("RESEARCH"),anyString(),anyString()))
                .thenReturn(new ShotPromptContextService.PreparedPrompt("rules","hash","v1",1,0,5,List.of()));
        when(ai.configured()).thenReturn(true);
        when(ai.model()).thenReturn("deepseek-v4-pro");
        when(paid.beginCall("RESEARCH","EPISODE_SCOPED_RESEARCH","deepseek-v4-pro",9000)).thenReturn(call);
        when(ai.auditTruthForEpisode(eq(episode),anyMap(),anyString())).thenAnswer(invocation -> {
            com.architecturalthinking.mediaos.system.AiUsageCapture.capture(new ObjectMapper().valueToTree(
                Map.of("usage",Map.of("input_tokens",7,"output_tokens",3,"total_tokens",10))));
            throw new IllegalStateException("schema invalid");
        });
        assertThrows(ResponseStatusException.class, () -> agent(true).generate(episode,0,"preview",UUID.randomUUID()));
        var order=inOrder(paid);
        order.verify(paid).beginCall("RESEARCH","EPISODE_SCOPED_RESEARCH","deepseek-v4-pro",9000);
        order.verify(paid).recordUsage(call,7,3,10,0,0);
        order.verify(paid).completeFailure(call,"schema invalid");
        verify(paid,never()).completeSuccess(call);
        assertNull(com.architecturalthinking.mediaos.system.AiUsageCapture.take());
    }

    @Test
    void sourceCorrectionCannotModifyLockedLegacyEpisode() {
        assertThrows(ResponseStatusException.class,() ->
            agent(true).attachSources(ProductionOverviewService.EPISODE_ID,1,
                    "https://example.com",UUID.randomUUID()));
        verify(workspace,never()).draft(any(),any(),any(),any(),anyInt(),any());
    }
}
