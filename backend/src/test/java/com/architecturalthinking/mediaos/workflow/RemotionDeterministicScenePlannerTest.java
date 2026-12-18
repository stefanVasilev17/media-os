package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import java.sql.DriverManager;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RemotionDeterministicScenePlannerTest {
    private static final ObjectMapper MAPPER=new ObjectMapper();
    private static final UUID PKG=UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID JOB=UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final String TAKE="33333333-3333-4333-8333-333333333333";
    private static final String SOURCE="a".repeat(64),VOICE="b".repeat(64);
    private static final BigDecimal DURATION=new BigDecimal("8.000");
    private static final String NARRATION="The server appears. The database appears. A request reaches the database. The database responds.";
    private static final String STORY="""
        {"assetKeys":["enterprise-server@4","database@1"],"visualGoal":"Review request and response",
         "cameraDirection":"Wide view","visualBeats":[
          {"beatId":"B1","cueAnchor":"The server appears.","direction":"Show the server.","assets":["enterprise-server@4"]},
          {"beatId":"B2","cueAnchor":"The database appears.","direction":"Show the database.","assets":["database@1"]},
          {"beatId":"B3","cueAnchor":"A request reaches the database.","direction":"Show the explicit transfer.\\nAT_MOTION_V1: [{\\"preset\\":\\"request-travel@1\\",\\"target\\":\\"enterprise-server@4\\",\\"fromPort\\":\\"out-1\\",\\"to\\":\\"database@1\\",\\"toPort\\":\\"in\\"}]","assets":["enterprise-server@4","database@1"]},
          {"beatId":"B4","cueAnchor":"The database responds.","direction":"Show the return.\\nAT_MOTION_V1: [{\\"preset\\":\\"response-return@1\\",\\"target\\":\\"enterprise-server@4\\",\\"fromPort\\":\\"out-1\\",\\"to\\":\\"database@1\\",\\"toPort\\":\\"in\\"}]","assets":["enterprise-server@4","database@1"]}
         ]}
        """;

    // Deliberately isolated provider-format fixture, not a production or paid voice take.
    private String alignment() {
        ObjectNode node=MAPPER.createObjectNode().putObject("alignment");
        var chars=node.putArray("characters");
        var starts=node.putArray("character_start_times_seconds");
        var ends=node.putArray("character_end_times_seconds");
        double t=.15;
        for(int cp:NARRATION.codePoints().toArray()) {
            chars.add(new String(Character.toChars(cp)));starts.add(t);
            t+=cp==' '? .11:.065;ends.add(t-.006);
        }
        ObjectNode outer=MAPPER.createObjectNode();outer.set("alignment",node);
        return outer.toString();
    }

    private record Fixture(EpisodeCodeWorkerPreflightService service,EpisodeMultiShotExecutionService jobs,
                           JdbcClient jdbc,JdbcClient.MappedQuerySpec<Object> query,
                           JdbcClient.StatementSpec statement,RemotionReusableAssetRegistry assets,EpisodePackageVoiceReadinessService readiness,
                           EpisodeCodeWorkerPreflightService.Source source) {}

    private Fixture fixture(String story,boolean current,String episode,String take) throws Exception {
        var registry=new RemotionReusableAssetRegistry(MAPPER);
        var verified=new EpisodePackageCueTimingVerifier(MAPPER).verify(NARRATION,story,alignment(),DURATION);
        assertTrue(verified.verified(),verified.failureCode());
        var task=new EpisodeMultiShotExecutionService.Task("SHOT01",1,1,TAKE,DURATION,"AWAITING_AGENT_IMPLEMENTATION",1);
        var job=new EpisodeMultiShotExecutionService.Job(JOB,PKG,PKG,episode,"PREPARED_NO_DISPATCH",
                "PREPARED_NO_DISPATCH",VOICE,SOURCE,RemotionGitDependencyPinService.REPOSITORY,
                "remotion-engine/src/episodes/"+episode.toLowerCase(java.util.Locale.ROOT)+"/",
                BigDecimal.ZERO,0,0,1,0,BigDecimal.ZERO,0,0,false,false,"2026-12-18",List.of(task));
        var jobs=mock(EpisodeMultiShotExecutionService.class);when(jobs.get(PKG,JOB)).thenReturn(job);
        var readiness=mock(EpisodePackageVoiceReadinessService.class);
        var ready=EpisodePackageVoiceReadinessService.evaluate(new EpisodePackageVoiceReadinessService.ShotInput(
                "SHOT01","Review fixture",1,1,NARRATION,story,UUID.fromString(TAKE),UUID.fromString(TAKE),
                DURATION,alignment(),false),new EpisodePackageCueTimingVerifier(MAPPER));
        assertEquals("VOICE_READY",ready.status());
        when(readiness.report(PKG)).thenReturn(new EpisodePackageVoiceReadinessService.EpisodeReadiness(
                PKG,episode,SOURCE,current?VOICE:"c".repeat(64),"READY",1,1,1,0,0,true,false,false,"",List.of(ready)));
        var source=new EpisodeCodeWorkerPreflightService.Source("SHOT01",1,1,take,DURATION,story,
                MAPPER.writeValueAsString(verified.cues()));
        var jdbc=mock(JdbcClient.class);var statement=mock(JdbcClient.StatementSpec.class);
        @SuppressWarnings("unchecked") JdbcClient.MappedQuerySpec<Object> query=mock(JdbcClient.MappedQuerySpec.class);
        when(jdbc.sql(anyString())).thenReturn(statement);
        when(statement.param(anyString(),any())).thenReturn(statement);
        when(statement.query(any(RowMapper.class))).thenReturn(query);
        when(query.list()).thenReturn(List.of(source));
        return new Fixture(new EpisodeCodeWorkerPreflightService(jdbc,MAPPER,jobs,readiness,registry),jobs,jdbc,query,statement,registry,readiness,source);
    }
    private RemotionDeterministicScenePlanner.Plan plan(String story,boolean current,String episode,String take)throws Exception {
        return fixture(story,current,episode,take).service().plan(PKG,JOB).shots().getFirst().deterministicScenePlan();
    }

    @Test void alignmentVerifierThroughReadOnlyPreflightAndBatchToNativeContract() throws Exception {
        var f=fixture(STORY,true,"EP008",TAKE);
        var shot=f.service().plan(PKG,JOB).shots().getFirst();
        var plan=shot.deterministicScenePlan();
        assertNotNull(plan);assertEquals(RemotionDeterministicScenePlanner.REVIEW,plan.status(),plan.blockers().toString());
        assertEquals(2,plan.sceneSpec().nodes().size());
        assertEquals(1,plan.sceneSpec().links().size());
        assertEquals(4,plan.sceneSpec().events().size());
        assertEquals(240,plan.sceneSpec().durationInFrames());
        for(int i=0;i<shot.verifiedCues().size();i++) {
            var c=shot.verifiedCues().get(i);var actual=plan.sceneSpec().cues().get(i);
            assertEquals(c.beatId(),actual.id());assertEquals(c.startFrame(),actual.startFrame());assertEquals(c.endFrame(),actual.endFrame());
        }
        assertEquals(plan,f.service().plan(PKG,JOB).shots().getFirst().deterministicScenePlan());
        assertFalse(plan.providerDispatchEnabled());assertFalse(plan.productionReleaseAllowed());
        var pins=mock(RemotionGitDependencyPinService.class);
        when(pins.verify()).thenReturn(new RemotionGitDependencyPinService.Pin("GIT_DEPENDENCIES_PINNED_AND_VERIFIED",
                RemotionGitDependencyPinService.REPOSITORY,"main","c".repeat(40),f.assets().fingerprint(),"d".repeat(64),9,List.of(),List.of(),false));
        when(pins.verifyCinematicCandidate("EP008")).thenReturn(new RemotionGitDependencyPinService.Pin(
                "CINEMATIC_CANDIDATE_SOURCE_VERIFIED_REVIEW_REQUIRED",RemotionGitDependencyPinService.REPOSITORY,
                "IMMUTABLE_CANDIDATE_COMMIT",RemotionCinematicCandidateCatalog.SOURCE_COMMIT,
                f.assets().cinematic().fingerprint(),"e".repeat(64),8,List.of(),List.of(),false));
        var motion=new RemotionGitDependencyPinService.Pin("MOTION_CANDIDATE_SOURCE_VERIFIED_REVIEW_REQUIRED",
                RemotionGitDependencyPinService.REPOSITORY,"IMMUTABLE_CANDIDATE_COMMIT",RemotionDeterministicScenePlanner.MOTION_BASE,
                plan.binding().motionCatalogSha256(),"f".repeat(64),3,List.of(),List.of(),false);
        when(pins.verifyMotionCandidate("EP008")).thenReturn(motion);
        when(f.query().list()).thenReturn(List.of(f.source()),List.of(new EpisodeCodeWorkerBatchManifestService.WorkingSource(
                "SHOT01",1,NARRATION,"Review fixture",STORY)));
        var manifest=new EpisodeCodeWorkerBatchManifestService(f.jdbc(),MAPPER,f.jobs(),f.service(),pins).prepareReadOnly(PKG,JOB);
        assertEquals(plan,manifest.shots().getFirst().deterministicScenePlan());
        assertEquals(motion,manifest.motionCandidateSourcePin());
        assertTrue(manifest.blockers().contains("DETERMINISTIC_SCENE_REQUIRES_NATIVE_VALIDATION_AND_DIRECTOR_REVIEW"));
        assertNull(manifest.productionInputSha256());assertFalse(manifest.canStartAgent());assertFalse(manifest.providerDispatchEnabled());
        verify(f.statement(),never()).update();
        String export=System.getProperty("phase4.scene.export");
        if(export!=null)Files.writeString(Path.of(export),MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(plan));
    }

    @Test void staleSnapshotAndChangedTakeCannotProduceComposition() throws Exception {
        for(var item:List.of(plan(STORY,false,"EP008",TAKE),plan(STORY,true,"EP008",UUID.randomUUID().toString()))) {
            assertEquals(RemotionDeterministicScenePlanner.BLOCKED,item.status());
            assertTrue(item.blockers().contains("VOICE_OR_JOB_SNAPSHOT_STALE"));assertNull(item.sceneSpec());
        }
    }

    @Test void existingLockedAndUnsupportedVersionNeverBecomeNewGeometry() throws Exception {
        for(String replacement:List.of("PHONE","enterprise-server@999")) {
            var result=plan(STORY.replace("enterprise-server@4",replacement),true,"EP008",TAKE);
            assertEquals(RemotionDeterministicScenePlanner.BLOCKED,result.status());
            assertTrue(result.blockers().contains("EXISTING_ASSET_REQUIRES_COMPATIBILITY_OR_VERSION_REVIEW"));
            assertFalse(result.reuse().stream().anyMatch(a->"NEW_ASSET_PROPOSAL_REQUIRED".equals(a.resolution())));
        }
    }

    @Test void missingAssetAndMissingBehaviorAreDistinct() throws Exception {
        var missing=plan(STORY.replace("enterprise-server@4","NOT_A_REAL_ASSET"),true,"EP008",TAKE);
        assertTrue(missing.blockers().contains("MISSING_ASSET_AFTER_ALL_CATALOGS"));
        var behavior=plan(STORY.replace("request-travel@1","unregistered-motion@1"),true,"EP008",TAKE);
        assertTrue(behavior.blockers().contains("MISSING_BEHAVIOR"));
        assertNull(behavior.sceneSpec());
    }

    @Test void noTechnicalActionIsInferredFromPlainDirectionAndOldEpisodesAreUntouched() throws Exception {
        var tree=MAPPER.readTree(STORY);
        for(var beat:tree.path("visualBeats"))((ObjectNode)beat).put("direction","A request is sent and the database fails.");
        var preview=plan(MAPPER.writeValueAsString(tree),true,"EP008",TAKE);
        assertEquals(2,preview.sceneSpec().events().size());
        assertTrue(preview.sceneSpec().events().stream().allMatch(e->e.preset().equals("asset-arrive@1")));
        assertTrue(preview.sceneSpec().links().isEmpty());
        assertNull(plan(STORY,true,"EP005",TAKE));
    }


    @Test
    @EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://(localhost|127\\.0\\.0\\.1):5432/media_os(?:_phase4_main)?")
    void postgresJsonbPreparedSnapshotMustMatchCurrentOriginalAndReverifiedVoiceCues() throws Exception {
        var f=fixture(STORY,true,"EP008",TAKE);
        String url=System.getenv("CI_POSTGRES_URL");
        try(var connection=DriverManager.getConnection(url,"media_os","media_os")) {
            connection.setAutoCommit(false);
            try {
                var db=JdbcClient.create(new SingleConnectionDataSource(connection,true));
                db.sql("create temporary table episode_multi_shot_execution_task(job_id uuid,shot_key text,shot_index int,narration_revision int,approved_take_id uuid,measured_audio_seconds numeric(12,3),original_visual_story jsonb,verified_cues jsonb)").update();
                db.sql("create temporary table episode_package_shot(package_id uuid,shot_key text,original_visual_story jsonb)").update();
                db.sql("insert into episode_package_shot values(:pkg,'SHOT01',cast(:story as jsonb))")
                        .param("pkg",PKG).param("story",STORY).update();
                db.sql("insert into episode_multi_shot_execution_task values(:job,'SHOT01',1,1,:take,:duration,cast(:story as jsonb),cast(:cues as jsonb))")
                        .param("job",JOB).param("take",UUID.fromString(TAKE)).param("duration",DURATION)
                        .param("story",STORY).param("cues",f.source().verifiedCues()).update();
                var service=new EpisodeCodeWorkerPreflightService(db,MAPPER,f.jobs(),f.readiness(),f.assets());
                var persisted=service.plan(PKG,JOB).shots().getFirst().deterministicScenePlan();
                assertEquals(RemotionDeterministicScenePlanner.REVIEW,persisted.status(),persisted.blockers().toString());
                assertEquals(f.service().plan(PKG,JOB).shots().getFirst().deterministicScenePlan().sceneSpec(),persisted.sceneSpec());
                db.sql("update episode_multi_shot_execution_task set verified_cues=jsonb_set(verified_cues,'{0,startSeconds}','0.2'::jsonb)").update();
                assertEquals(RemotionDeterministicScenePlanner.BLOCKED,service.plan(PKG,JOB).shots().getFirst().deterministicScenePlan().status());
                db.sql("update episode_multi_shot_execution_task set verified_cues=cast(:cues as jsonb), original_visual_story=jsonb_set(original_visual_story,'{visualGoal}','\"tampered\"'::jsonb)")
                        .param("cues",f.source().verifiedCues()).update();
                assertEquals(RemotionDeterministicScenePlanner.BLOCKED,service.plan(PKG,JOB).shots().getFirst().deterministicScenePlan().status());
            } finally { connection.rollback(); }
        }
    }

    @Test void immutableMotionBlobPinFailsClosedOnDrift() throws Exception {
        var registry=new RemotionReusableAssetRegistry(MAPPER);
        var catalog=RemotionMotionCandidateCatalog.load(MAPPER,registry);
        var github=mock(RemotionGitDependencyPinService.GitHubEvidenceSource.class);
        for(var source:catalog.view().sources())when(github.fileBlob(RemotionGitDependencyPinService.REPOSITORY,
                source.path(),RemotionDeterministicScenePlanner.MOTION_BASE)).thenReturn(source.gitBlobSha());
        var pin=new RemotionGitDependencyPinService(github,registry);
        assertEquals("MOTION_CANDIDATE_SOURCE_VERIFIED_REVIEW_REQUIRED",pin.verifyMotionCandidate("EP008").status());
        when(github.fileBlob(anyString(),anyString(),anyString())).thenReturn("0".repeat(40));
        var drift=pin.verifyMotionCandidate("EP008");assertEquals("GIT_DEPENDENCIES_BLOCKED",drift.status());
        assertFalse(drift.canDispatchProvider());assertThrows(IllegalArgumentException.class,()->pin.verifyMotionCandidate("EP005"));
    }
}
