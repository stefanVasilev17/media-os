package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.StorageHealthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnabledIfEnvironmentVariable(named = "CI_POSTGRES_URL", matches = "jdbc:postgresql://127\\.0\\.0\\.1:55449/mediaos_unified_ci")
class FinalAssemblyRecoveryPostgresTest {
    @Test
    void staleJobRequiresExplicitRetryAndDuplicateApprovalsDoNotStartThirdJob() {
        var source = new DriverManagerDataSource(System.getenv("CI_POSTGRES_URL"), "media_os", "media_os");
        var jdbc = JdbcClient.create(source);
        var tx = new TransactionTemplate(new DataSourceTransactionManager(source));
        var workspaces = mock(EpisodeWorkspaceService.class);
        var intake = mock(EpisodeRevisionVideoController.class);
        var review = mock(EpisodeRevisionVideoReviewController.class);
        var objects = mock(MediaObjectStore.class);
        var controller = new EpisodeFinalVideoController(jdbc, new ObjectMapper(), workspaces, intake, review,
                mock(StorageHealthService.class), objects);
        var episode = UUID.randomUUID();
        var issuer = "https://ci.example.invalid";
        var subject = "fixture-" + episode;
        var jwt = Jwt.withTokenValue("fixture").header("alg", "none").issuer(issuer).subject(subject)
                .issuedAt(Instant.now()).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,
                List.of(new SimpleGrantedAuthority("ROLE_DIRECTOR"))));
        jdbc.sql("insert into episode(id,project_id,episode_number,title,current_stage,status) values(:id,:project,'EP997','CI assembly','VISUAL','DRAFT')")
                .param("id", episode).param("project", ProductionOverviewService.PROJECT_ID).update();
        try {
            jdbc.sql("""
                insert into episode_workspace_event(id,episode_id,event_type,note,actor_issuer,actor_subject)
                values(:id,:episode,'EPISODE_CREATED','CI fixture',:issuer,:subject)
                """).param("id", UUID.randomUUID()).param("episode", episode).param("issuer", issuer).param("subject", subject).update();
            when(intake.ready()).thenReturn(true);
            when(intake.lockDraftEpisode(episode)).thenReturn("EP997");
            when(workspaces.episode(episode)).thenReturn(Map.of("episodeNumber", "EP997"));
            when(workspaces.stages(episode)).thenReturn(List.of(Map.of("stageKey", "SCRIPT", "status", "LOCKED", "artifact",
                    Map.of("timeline", List.of(Map.of("shotKey", "SHOT 01"), Map.of("shotKey", "SHOT 02"))))));
            for (String shot : List.of("SHOT 01", "SHOT 02")) {
                var render = UUID.randomUUID();
                var digest = "a".repeat(64);
                jdbc.sql("""
                    insert into remotion_render(id,project_id,episode_id,composition_id,render_key,engine_version,input_props,
                      render_hash,profile,status,width,height,fps,duration_in_frames,progress)
                    values(:id,:project,:episode,'AT-FACTORY-REVISION-SHOT',:key,'fixture','{}',:hash,'REVIEW','SUCCEEDED',1920,1080,30,30,100)
                    """).param("id", render).param("project", ProductionOverviewService.PROJECT_ID).param("episode", episode)
                        .param("key", shot).param("hash", render.toString()).update();
                var voice = UUID.randomUUID();
                jdbc.sql("""
                    insert into episode_shot_revision(id,episode_id,shot_key,revision,based_on_script_revision,status,narration)
                    values(:id,:episode,:shot,1,1,'LOCKED','fixture')
                    """).param("id", UUID.randomUUID()).param("episode", episode).param("shot", shot).update();
                jdbc.sql("""
                    insert into episode_revision_voice_take(id,episode_id,shot_key,shot_revision,take_number,audio,content_type,file_name)
                    values(:id,:episode,:shot,1,1,decode('00','hex'),'audio/wav','ci.wav')
                    """).param("id", voice).param("episode", episode).param("shot", shot).update();
                jdbc.sql("""
                    insert into episode_revision_video_lock(episode_id,shot_key,shot_revision,script_revision,render_id,artifact_sha256,voice_take_id,inputs,actor_issuer,actor_subject,director_note)
                    values(:episode,:shot,1,1,:render,:sha,:voice,'{}',:issuer,:subject,'fixture approval')
                    """).param("episode", episode).param("shot", shot).param("render", render).param("sha", digest)
                        .param("voice", voice).param("issuer", issuer).param("subject", subject).update();
                var asset = new EpisodeRevisionVideoReviewController.Asset(render, "fixture/" + render, digest, 1024, 30, "{}");
                when(review.asset(episode, render)).thenReturn(asset);
                when(review.validateInputs(episode, "EP997", shot, 1, asset)).thenReturn(Map.of("voiceTakeId", voice));
            }
            var first = (UUID) tx.execute(s -> controller.queue(episode, approve(null))).get("renderId");
            jdbc.sql("update remotion_render set status='RUNNING',started_at=now()-interval '61 minutes' where id=:id").param("id", first).update();
            controller.process();
            verifyNoInteractions(objects);
            var failed = tx.execute(s -> controller.queue(episode, approve(null)));
            assertEquals(first, failed.get("renderId"));
            assertEquals("FAILED", failed.get("status"));
            assertThrows(ResponseStatusException.class, () -> tx.execute(s -> controller.queue(episode, approve(UUID.randomUUID()))));
            var retry = tx.execute(s -> controller.queue(episode, approve(first)));
            assertEquals("QUEUED", retry.get("status"));
            assertNotEquals(first, retry.get("renderId"));
            assertEquals(failed.get("lineage"), retry.get("lineage"));
            assertEquals(retry.get("renderId"), tx.execute(s -> controller.queue(episode, approve(first))).get("renderId"));
            assertEquals(2, jdbc.sql("select count(*) from remotion_render where episode_id=:id and composition_id=:composition")
                    .param("id", episode).param("composition", EpisodeFinalVideoController.COMPOSITION).query(Integer.class).single());
        } finally {
            SecurityContextHolder.clearContext();
            for (var table : List.of("episode_revision_video_lock", "episode_revision_voice_take", "episode_shot_revision", "episode_workspace_event", "remotion_render"))
                jdbc.sql("delete from " + table + " where episode_id=:id").param("id", episode).update();
            jdbc.sql("delete from episode where id=:id").param("id", episode).update();
        }
    }

    private static EpisodeFinalVideoController.Approval approve(UUID retryOf) {
        return new EpisodeFinalVideoController.Approval("DIRECTOR_APPROVE_FINAL_ASSEMBLY", "Disposable CI approval", retryOf);
    }
}
