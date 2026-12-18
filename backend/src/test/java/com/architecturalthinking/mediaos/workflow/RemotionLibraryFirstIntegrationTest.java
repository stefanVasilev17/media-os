package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RemotionLibraryFirstIntegrationTest {
    private static final String STORY="""
            {"assetKeys":["PHONE","SERVER","REDIS","server@3","LOAD_BALANCER"],
             "visualBeats":[{"beatId":"B1","assets":["KAFKA"]}]}
            """;
    private static final String CUES="""
            [{"beatId":"B1","cueAnchor":"request","startSeconds":0.0,"endSeconds":2.0}]
            """;

    @Test void actualReadOnlyPreflightAndBatchDiscoverExistingVersionsAndBlockProduction() {
        var mapper=new ObjectMapper();
        var registry=new RemotionReusableAssetRegistry(mapper);
        UUID pkg=UUID.randomUUID(),jobId=UUID.randomUUID();
        String take=UUID.randomUUID().toString(),source="a".repeat(64),voice="b".repeat(64);
        var task=new EpisodeMultiShotExecutionService.Task("SHOT01",1,1,take,new BigDecimal("2.0"),
                "AWAITING_AGENT_IMPLEMENTATION",1);
        String prefix="remotion-engine/src/episodes/ep008/";
        var job=new EpisodeMultiShotExecutionService.Job(jobId,UUID.randomUUID(),UUID.randomUUID(),"EP008",
                "PREPARED_NO_DISPATCH","PREPARED_NO_DISPATCH",voice,source,
                RemotionGitDependencyPinService.REPOSITORY,prefix,BigDecimal.ZERO,0,0,
                1,0,BigDecimal.ZERO,0,0,false,false,"2026-12-18",List.of(task));
        var jobs=mock(EpisodeMultiShotExecutionService.class);
        when(jobs.get(pkg,jobId)).thenReturn(job);
        var readiness=mock(EpisodePackageVoiceReadinessService.class);
        when(readiness.report(pkg)).thenReturn(new EpisodePackageVoiceReadinessService.EpisodeReadiness(
                pkg,"EP008",source,voice,"READY",1,1,1,0,0,true,false,false,"",List.of()));

        var jdbc=mock(JdbcClient.class);
        var statement=mock(JdbcClient.StatementSpec.class);
        var preflightRows=new EpisodeCodeWorkerPreflightService.Source("SHOT01",1,1,take,
                new BigDecimal("2.0"),STORY,CUES);
        var manifestRows=new EpisodeCodeWorkerBatchManifestService.WorkingSource("SHOT01",1,"Request","Calm",STORY);
        @SuppressWarnings("unchecked")
        JdbcClient.MappedQuerySpec<Object> query=mock(JdbcClient.MappedQuerySpec.class);
        when(jdbc.sql(anyString())).thenReturn(statement);
        when(statement.param(anyString(),any())).thenReturn(statement);
        when(statement.query(any(RowMapper.class))).thenReturn(query);
        when(query.list()).thenReturn(List.of(preflightRows),List.of(preflightRows),List.of(manifestRows),
                List.of(preflightRows),List.of(manifestRows));

        var service=new EpisodeCodeWorkerPreflightService(jdbc,mapper,jobs,readiness,registry);
        var plan=service.plan(pkg,jobId);
        assertEquals(52,plan.registeredAssets());
        assertNotNull(plan.motionLibrary());
        assertEquals(17,plan.motionLibrary().registeredPresets());
        assertEquals("REVIEW_ONLY_NEVER_AUTO_PROMOTE",plan.motionLibrary().status());
        assertEquals(0,plan.missingAssetKeys());
        assertEquals("CINEMATIC_CANDIDATE_BUILD_RENDER_REVIEW_AND_SOURCE_PIN_REQUIRED",plan.dependencyStatus());
        assertEquals(60,plan.shots().getFirst().durationInFrames());
        assertFalse(plan.canStartAgent());

        var pins=mock(RemotionGitDependencyPinService.class);
        var legacyPin=new RemotionGitDependencyPinService.Pin("GIT_DEPENDENCIES_PINNED_AND_VERIFIED",
                job.repository(),"main","c".repeat(40),registry.fingerprint(),"d".repeat(64),9,List.of(),List.of(),false);
        var candidatePin=new RemotionGitDependencyPinService.Pin("CINEMATIC_CANDIDATE_SOURCE_VERIFIED_REVIEW_REQUIRED",
                job.repository(),"IMMUTABLE_CANDIDATE_COMMIT",RemotionCinematicCandidateCatalog.SOURCE_COMMIT,
                registry.cinematic().fingerprint(),"e".repeat(64),8,List.of(),List.of(),false);
        when(pins.verify()).thenReturn(legacyPin);
        when(pins.verifyCinematicCandidate("EP008")).thenReturn(candidatePin);
        var manifestService=new EpisodeCodeWorkerBatchManifestService(jdbc,mapper,jobs,service,pins);
        var manifest=manifestService.prepareReadOnly(pkg,jobId);
        assertEquals("SOURCE_MANIFEST_BLOCKED",manifest.status());
        assertTrue(manifest.blockers().contains("CINEMATIC_CANDIDATE_REQUIRES_DIRECTOR_REVIEW"));
        assertTrue(manifest.shots().getFirst().proposedNewAssetKeys().isEmpty());
        assertNull(manifest.productionInputSha256());
        assertEquals(candidatePin,manifest.cinematicCandidateSourcePin());
        assertFalse(manifest.canStartAgent());
        assertFalse(manifest.providerDispatchEnabled());
        assertEquals(1,manifest.shots().getFirst().assets().stream()
                .filter(a->"IMPORT_ONLY_LOCKED_SOURCE".equals(a.reviewStatus())).count());

        when(pins.verifyCinematicCandidate("EP008")).thenReturn(new RemotionGitDependencyPinService.Pin(
                "GIT_DEPENDENCIES_BLOCKED",job.repository(),"IMMUTABLE_CANDIDATE_COMMIT",
                RemotionCinematicCandidateCatalog.SOURCE_COMMIT,registry.cinematic().fingerprint(),
                null,0,List.of(),List.of("GIT_DEPENDENCY_INVALID_OR_DRIFTED"),false));
        var drifted=manifestService.prepareReadOnly(pkg,jobId);
        assertTrue(drifted.blockers().contains("CINEMATIC_CANDIDATE_SOURCE_NOT_VERIFIED"));
        assertNull(drifted.productionInputSha256());
        verify(statement,never()).update();
        verify(pins,times(2)).verifyCinematicCandidate("EP008");
    }
}
