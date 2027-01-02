package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.RemotionCpuWorkerController;
import com.architecturalthinking.mediaos.remotion.RemotionRenderController;
import com.architecturalthinking.mediaos.remotion.StorageHealthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/** Retired episodes disappear from the lists and the render queue; their rows and owner checks stay. */
@EnabledIfEnvironmentVariable(named = "CI_POSTGRES_URL", matches = "jdbc:postgresql://(localhost|127\\.0\\.0\\.1):(5432|55467)/media_os")
class RetiredEpisodesPostgresTest {
    private static final UUID PROJECT = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final String ISSUER = "https://retired.test", KEY = "retired-key", SOURCE = "a".repeat(40);

    private final DriverManagerDataSource source = new DriverManagerDataSource(System.getenv("CI_POSTGRES_URL"), "media_os", "media_os");
    private final JdbcClient jdbc = JdbcClient.create(source);
    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void migrate() {
        Flyway.configure().dataSource(source).load().migrate();
        signIn("owner");
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void theLibraryListsOnlyLiveEpisodes() {
        rolledBack(() -> {
            for (String key : List.of("EP005", "EP006", "EP007", "EP0072", "EP00722")) episode(key);
            var listed = new EpisodePackageImportService(jdbc, mapper, null).list().stream()
                    .map(row -> row.get("episodeKey")).sorted().toList();
            assertEquals(List.of("EP005", "EP00722"), listed);
        });
    }

    @Test
    void theWorkerNeverReceivesARetiredShot() {
        rolledBack(() -> {
            jdbc.sql("update remotion_render set status='FAILED' where status='QUEUED'").update();
            var worker = new RemotionCpuWorkerController(jdbc, mapper, mock(StorageHealthService.class), KEY);
            for (String key : List.of("EP006", "EP007", "EP0072")) render(episode(key), key + "-SHOT01-ANY-V1-VISUAL", "QUEUED");
            assertNull(claimed(worker));
            UUID live = render(episode("EP00722"), "EP00722-SHOT01-ANY-V1-VISUAL", "QUEUED");
            assertEquals(live, claimed(worker));
        });
    }

    @Test
    void onlyTheOwnerStillSeesASavedRetiredVideo() {
        rolledBack(() -> {
            var renders = new RemotionRenderController(jdbc, mapper, null, null);
            UUID saved = render(episode("EP0072"), "EP0072-SHOT03-LOCAL-TRUST-V1-VISUAL", "SUCCEEDED");
            UUID foreign = render(episode("EP007"), "EP006-SHOT01-HUMAN-ACTION-V1-VISUAL", "SUCCEEDED");
            assertEquals("READY", renders.render(saved).get("status"));
            assertThrows(ResponseStatusException.class, () -> renders.render(foreign));
            assertThrows(ResponseStatusException.class, () -> renders.ensureRender("EP0072-SHOT03-LOCAL-TRUST-V1-VISUAL", null));
            signIn("someone-else");
            assertThrows(ResponseStatusException.class, () -> renders.render(saved));
            assertThrows(ResponseStatusException.class, () -> renders.video(saved, null, false));
        });
    }

    private UUID claimed(RemotionCpuWorkerController worker) {
        var body = worker.claim(KEY, "retired-worker", SOURCE, "").getBody();
        return body == null || body.get("renderId") == null ? null : UUID.fromString(body.get("renderId").toString());
    }

    @Test
    void theSharedScenePathRefusesARetiredShot() {
        rolledBack(() -> {
            var scenes = new AuthoredSceneRenderService(jdbc, mapper, mock(EpisodePackageCueTimingVerifier.class),
                    mock(MediaObjectStore.class), mock(StorageHealthService.class));
            UUID retired = episode("EP0072"), live = episode("EP00722");
            for (UUID packageId : List.of(retired, live)) shot(packageId);
            assertEquals("SHOT01", scenes.state(live, "SHOT01").shotKey());
            assertThrows(ResponseStatusException.class, () -> scenes.state(retired, "SHOT01"));
            // Both episodes have shared-path renders in production; the rollback restores the real rule.
            jdbc.sql("create or replace function universal_first_pass_package(pkg uuid) returns boolean language sql stable as 'select true'").update();
            var films = new Ep004DirectorSimpleFilmController(jdbc, mock(MediaObjectStore.class));
            var refused = assertThrows(ResponseStatusException.class, () -> films.lock(retired, "SHOT01", null, new MockHttpServletRequest()));
            assertEquals(HttpStatus.NOT_FOUND, refused.getStatusCode());
            refused = assertThrows(ResponseStatusException.class, () -> films.lock(live, "SHOT01", null, new MockHttpServletRequest()));
            assertEquals(HttpStatus.CONFLICT, refused.getStatusCode());
        });
    }

    private void shot(UUID packageId) {
        jdbc.sql("""
                insert into episode_package_shot(id,package_id,shot_key,shot_index,title,original_narration,original_voice_direction,original_visual_story,editorial_seconds)
                values(gen_random_uuid(),:package,'SHOT01',1,'Synthetic','Synthetic narration for tests','Neutral pace','{}',15)
                """).param("package", packageId).update();
    }

    private void rolledBack(Runnable work) {
        new TransactionTemplate(new DataSourceTransactionManager(source)).executeWithoutResult(status -> {
            status.setRollbackOnly();
            work.run();
        });
    }

    private UUID episode(String key) {
        UUID id = UUID.randomUUID(), audit = UUID.randomUUID(), anchor = UUID.randomUUID();
        jdbc.sql("insert into episode(id,project_id,episode_number,title,current_stage,status) values(:id,:project,:number,'Synthetic','VISUAL','DRAFT')")
                .param("id", anchor).param("project", PROJECT).param("number", "T" + anchor.toString().substring(0, 8)).update();
        jdbc.sql("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed) values(:id,:episode,'VISUAL','FIXTURE',0,'[]',true)")
                .param("id", audit).param("episode", anchor).update();
        jdbc.sql("""
                insert into episode_package_import(id,request_id,episode_key,title,schema_version,source_file_name,source_sha256,
                  original_source_text,source_document,shot_count,beat_count,director_issuer,director_subject,preflight_audit_id)
                values(:id,gen_random_uuid(),:key,'Synthetic','mediaos.episode-package.v1','fixture.json',:sha,'{}','{}',1,1,:issuer,'owner',:audit)
                """).param("id", id).param("key", key).param("sha", "d".repeat(64)).param("issuer", ISSUER).param("audit", audit).update();
        return id;
    }

    private UUID render(UUID packageId, String composition, String status) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                insert into remotion_render(id,project_id,composition_id,render_key,engine_version,render_hash,profile,status,
                  width,height,fps,duration_in_frames,input_props)
                values(:id,:project,:composition,'synthetic','synthetic',:hash,'REVIEW',:status,1920,1080,30,900,
                  jsonb_build_object('packageId',cast(:package as text),'expectedSourceCommit',cast(:source as text)))
                """).param("id", id).param("project", PROJECT).param("composition", composition).param("hash", id.toString())
                .param("status", status).param("package", packageId.toString()).param("source", SOURCE).update();
        return id;
    }

    private static void signIn(String subject) {
        Jwt jwt = Jwt.withTokenValue("test").header("alg", "none").claim("iss", ISSUER).subject(subject).build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_DIRECTOR"))));
    }
}
