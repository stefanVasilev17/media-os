package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.control.PackageFirstPassTiming;
import com.architecturalthinking.mediaos.remotion.EpisodeFactoryWorkerMediaController;
import com.architecturalthinking.mediaos.remotion.RemotionCpuWorkerController;
import com.architecturalthinking.mediaos.remotion.StorageHealthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Every real migration, the real worker claim and media routes, and a stand-in for the CPU itself. Nothing is rendered or paid. */
@EnabledIfEnvironmentVariable(named = "CI_POSTGRES_URL", matches = ".+")
class RenderAllPostgresTest {
    private static final int SHOTS = 4, FIRST = 150, NEXT = 204;
    private static final String OLD = "d".repeat(40), FIXED = "e".repeat(40), WORKER = "fixture-worker";
    private static final String NARRATION = "The approved narration begins now.";
    private static String schema;
    private static JdbcTemplate root;
    private static DriverManagerDataSource ds;

    private final MediaObjectStore objects = mock(MediaObjectStore.class);
    private final StorageHealthService storage = mock(StorageHealthService.class);
    private final Map<String, BigDecimal> transitions = new HashMap<>();
    private final List<String> compared = new ArrayList<>();
    private JdbcClient jdbc;
    private TransactionTemplate tx;
    private AuthoredSceneRenderService scenes;
    private RenderAllService runs;
    private RemotionCpuWorkerController cpu;
    private EpisodeFactoryWorkerMediaController media;
    private UUID pkg, episode;
    private String key;

    @BeforeAll static void migrate() {
        String url = System.getenv("CI_POSTGRES_URL");
        schema = "render_all_" + UUID.randomUUID().toString().replace("-", "");
        root = new JdbcTemplate(new DriverManagerDataSource(url, "media_os", "media_os"));
        root.execute("create schema " + schema);
        ds = new DriverManagerDataSource(url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema, "media_os", "media_os");
        Flyway.configure().dataSource(ds).schemas(schema).load().migrate();
    }
    @AfterAll static void drop() { root.execute("drop schema " + schema + " cascade"); }
    @AfterEach void signOut() { SecurityContextHolder.clearContext(); }

    private static void signIn(String subject) {
        Jwt jwt = Jwt.withTokenValue("test").header("alg", "none").claim("iss", "https://render.test").subject(subject).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_DIRECTOR"))));
    }

    @BeforeEach void episode() {
        jdbc = JdbcClient.create(ds);
        var manager = new DataSourceTransactionManager(ds);
        tx = new TransactionTemplate(manager);
        when(objects.writable()).thenReturn(true);
        var verifier = mock(EpisodePackageCueTimingVerifier.class);
        when(verifier.firstPassTimeline(any(), any(), any(), any(), anyInt())).thenAnswer(call -> {
            int lead = call.getArgument(4);
            return new PackageFirstPassTiming.Timeline(lead + FIRST, lead, FIRST,
                List.of(new PackageFirstPassTiming.Beat("B1", "beat-1", "The approved narration", lead + 1, lead + FIRST)));
        });
        scenes = new AuthoredSceneRenderService(jdbc, new ObjectMapper(), verifier, objects, storage);
        var film = new Ep004DirectorSimpleFilmController(jdbc, objects);
        var transition = new RenderAllTransition(objects) {
            @Override public BigDecimal psnr(Video previous, Video next) {
                compared.add(next.key());
                return transitions.getOrDefault(shotOf(next.key()), new BigDecimal("41.5"));
            }
        };
        runs = new RenderAllService(jdbc, scenes, objects, transition, film, manager);
        cpu = new RemotionCpuWorkerController(jdbc, new ObjectMapper(), storage, "qa-key");
        media = new EpisodeFactoryWorkerMediaController(jdbc, "qa-key", objects);
        signIn("owner");
        jdbc.sql("update remotion_render set status='FAILED' where status in ('QUEUED','RUNNING')").update();
        jdbc.sql("delete from episode_factory_worker_capability").update();
        // A run left open by another test must not be advanced here.
        jdbc.sql("update render_all_run set state='STOPPED' where state='RUNNING'").update();
        newPackage();
    }

    private String shotOf(String objectKey) {
        return jdbc.sql("select input_props->>'shotKey' from remotion_render where video_object_key=:key").param("key", objectKey).query(String.class).single();
    }

    private void newPackage() {
        pkg = UUID.randomUUID(); episode = UUID.randomUUID();
        key = "EP" + (100 + jdbc.sql("select count(*) from episode_package_import").query(Integer.class).single());
        UUID project = UUID.randomUUID();
        jdbc.sql("insert into project(id,name,slug,status) values(:id,'fixture',:slug,'ACTIVE')").param("id", project).param("slug", project.toString()).update();
        jdbc.sql("insert into episode(id,project_id,episode_number,title,current_stage,status) values(:id,:p,:key,'Render all fixture','VISUAL','DRAFT')")
            .param("id", episode).param("p", project).param("key", key).update();
        var stories = IntStream.rangeClosed(1, SHOTS).mapToObj(i -> "{\"shotKey\":\"SHOT0" + i + "\",\"visualBeats\":[{\"beatId\":\"B1\",\"cueAnchor\":\"The approved narration\"}]}").toList();
        String source = "{\"sourceApproval\":{\"script\":\"DIRECTOR_APPROVED\",\"visualStoryline\":\"DIRECTOR_APPROVED\"},\"shots\":[" + String.join(",", stories) + "]}";
        jdbc.sql("""
            insert into episode_package_import(id,request_id,episode_key,title,schema_version,source_file_name,source_sha256,
                original_source_text,source_document,shot_count,beat_count,director_issuer,director_subject,preflight_audit_id)
            values(:id,gen_random_uuid(),:key,'Render all','mediaos.episode-package.v1','fixture.json',:hash,:source,cast(:source as jsonb),
                :shots,:shots,'https://render.test','owner',gen_random_uuid())
            """).param("id", pkg).param("key", key).param("hash", EpisodePackageValidator.sha256(source)).param("source", source).param("shots", SHOTS).update();
        for (int i = 1; i <= SHOTS; i++) {
            UUID shot = UUID.randomUUID();
            jdbc.sql("""
                insert into episode_package_shot(id,package_id,shot_key,shot_index,title,original_narration,original_voice_direction,original_visual_story,editorial_seconds)
                values(:shot,:pkg,:key,:idx,'Shot title',:narration,'Natural documentary voice',cast(:story as jsonb),5)
                """).param("shot", shot).param("pkg", pkg).param("key", "SHOT0" + i).param("idx", i).param("narration", NARRATION).param("story", stories.get(i - 1)).update();
            jdbc.sql("insert into episode_package_shot_revision(id,shot_id,revision,narration,voice_direction,actor_issuer,actor_subject) values(gen_random_uuid(),:shot,1,:narration,'Natural documentary voice','https://render.test','owner')")
                .param("shot", shot).param("narration", NARRATION).update();
            voice("SHOT0" + i, 1);
        }
    }
    private UUID shot(String shotKey) {
        return jdbc.sql("select id from episode_package_shot where package_id=:pkg and shot_key=:key").param("pkg", pkg).param("key", shotKey).query(UUID.class).single();
    }
    private void voice(String shotKey, int number) {
        UUID take = UUID.randomUUID(), shot = shot(shotKey);
        jdbc.sql("""
            insert into episode_package_voice_take(id,shot_id,revision,take_number,content_type,file_name,model_id,voice_id,output_format,
                generated_alignment,duration_seconds,audio_object_key,audio_sha256,audio_size_bytes,storage_status)
            values(:take,:shot,1,:number,'audio/mpeg','fixture.mp3','eleven_v4','fixture','mp3_44100_128',
                jsonb_build_object('mediaos_spoken_script_sha256',:spoken),5,:object,repeat('b',64),1024,'OBJECT_VERIFIED')
            """).param("take", take).param("shot", shot).param("number", number).param("spoken", EpisodePackageValidator.sha256(NARRATION))
            .param("object", "mediaos/media/voice/v1/" + key + "/" + shotKey + "/" + take + ".mp3").update();
        jdbc.sql("insert into episode_package_voice_choice(id,shot_id,revision,take_id,actor_issuer,actor_subject,selected_at) values(gen_random_uuid(),:shot,1,:take,'https://render.test','owner',clock_timestamp())")
            .param("shot", shot).param("take", take).update();
    }
    private void worker(String commit, int scenes) {
        jdbc.sql("delete from episode_factory_worker_capability").update();
        jdbc.sql("""
            insert into episode_factory_worker_capability(worker_id,source_commit,bundled_scenes,build_checked,universal_scene_build_checked,reviewed_release_protocol,reviewed_baseline)
            values(:worker,:commit,cast(:scenes as jsonb),true,true,true,true)
            """).param("worker", WORKER).param("commit", commit).param("scenes", "[" + String.join(",",
                IntStream.rangeClosed(1, scenes).mapToObj(i -> "\"" + key + "-SHOT0" + i + "\"").toList()) + "]").update();
    }
    private UUID audit(String suffix) {
        UUID audit = UUID.randomUUID();
        jdbc.sql("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed) values(:id,:ep,'ALL',:action,0,'[]',true)")
            .param("id", audit).param("ep", episode).param("action", ("POST__API_V1_EPISODE_PACKAGES_" + pkg.toString().replace('-', '_') + "_" + suffix).toUpperCase(Locale.ROOT)).update();
        return audit;
    }
    private RenderAllService.State start(String commit, int frames, String... fixes) {
        UUID audit = audit("RENDER_ALL");
        return tx.execute(t -> runs.start(pkg, new RenderAllService.StartRequest(UUID.randomUUID(), commit, List.of(fixes), frames, true), audit));
    }
    private List<String> states() { return runs.state(pkg).shots().stream().map(RenderAllService.Shot::state).toList(); }
    private String run() { return runs.state(pkg).run() == null ? "NONE" : runs.state(pkg).run().state(); }
    private int paid() {
        return jdbc.sql("select count(*) from authored_scene_render_receipt a join episode_package_shot s on s.id=a.shot_id where s.package_id=:pkg")
            .param("pkg", pkg).query(Integer.class).single();
    }

    /** The worker's side of one SHOT: claim, private voice, predecessor, verified MP4. Returns the SHOT it was given. */
    private String renderOne(String commit, boolean succeed) {
        // The runner has no signed-in user; everything must come from the stored approval.
        SecurityContextHolder.clearContext();
        runs.advance(); runs.advance();
        var claimed = cpu.claim("qa-key", WORKER, commit, "REVIEWED-SCENE");
        if (claimed.getStatusCode().value() == 204) { signIn("owner"); return null; }
        UUID render = (UUID) claimed.getBody().get("renderId");
        var props = (Map<?, ?>) claimed.getBody().get("inputProps");
        media.voice(render, "qa-key", WORKER);
        if (props.get("previousRenderId") != null) {
            UUID previous = UUID.fromString(props.get("previousRenderId").toString());
            media.source(render, previous, "qa-key", WORKER);
            verify(objects, atLeastOnce()).downloadVideoVerified(eq(MediaObjectStore.videoKey(previous)), eq(hash(previous)), eq(2048L));
        }
        if (succeed) jdbc.sql("""
            update remotion_render set status='SUCCEEDED',progress=100,finished_at=now(),media_type='video/mp4',video_object_key=:key,
                video_sha256=:hash,video_object_bytes=2048,video_storage_verified_at=now(),video_retention_class='DIRECTOR_REVIEW_PROTECTED' where id=:render
            """).param("render", render).param("key", MediaObjectStore.videoKey(render)).param("hash", hash(render)).update();
        else jdbc.sql("update remotion_render set status='FAILED',error='Synthetic worker failure' where id=:render").param("render", render).update();
        signIn("owner");
        return props.get("shotKey").toString();
    }
    private static String hash(UUID render) { return EpisodePackageValidator.sha256(render.toString()); }
    private List<String> renderUntilIdle(String commit) {
        var order = new ArrayList<String>();
        for (String shot = renderOne(commit, true); shot != null; shot = renderOne(commit, true)) order.add(shot);
        return order;
    }
    private List<UUID> videos() { return runs.state(pkg).shots().stream().map(s -> UUID.fromString(s.renderId())).toList(); }
    private UUID runId() { return UUID.fromString(runs.state(pkg).run().id()); }
    private static void refused(org.junit.jupiter.api.function.Executable action) { assertThrows(ResponseStatusException.class, action); }

    @Test void oneApprovalRendersEveryShotInOrderAndOneLockSealsTheFilm() {
        assertFalse(runs.state(pkg).available());
        worker(OLD, 3);
        // One missing scene blocks the whole button; the Director is never left with half a film for a known reason.
        assertEquals(List.of("SCENE_NOT_ON_WORKER"), runs.state(pkg).blockers());
        refused(() -> start(OLD, 9000));
        worker(OLD, SHOTS);
        var ready = runs.state(pkg);
        assertTrue(ready.ready());
        int total = ready.shots().stream().mapToInt(RenderAllService.Shot::durationInFrames).sum();
        assertEquals(FIRST + 3 * NEXT, total);
        refused(() -> start(OLD, total - 1));
        refused(() -> start(FIXED, total));
        refused(() -> start(OLD, total, "SHOT02"));
        refused(() -> tx.execute(t -> runs.start(pkg, new RenderAllService.StartRequest(UUID.randomUUID(), OLD, List.of(), total, false), audit("RENDER_ALL"))));
        // An audit for another action can never open a run.
        assertThrows(DataAccessException.class, () -> tx.execute(t -> runs.start(pkg,
            new RenderAllService.StartRequest(UUID.randomUUID(), OLD, List.of(), total, true), audit("FILM_ASSEMBLE"))));

        UUID audit = audit("RENDER_ALL");
        var request = new RenderAllService.StartRequest(UUID.randomUUID(), OLD, List.of(), total, true);
        assertEquals("RUNNING", tx.execute(t -> runs.start(pkg, request, audit)).run().state());
        // A lost response or a second click returns the same approval.
        assertEquals("RUNNING", tx.execute(t -> runs.start(pkg, request, audit)).run().state());
        assertEquals(1, jdbc.sql("select count(*) from render_all_run where package_id=:pkg").param("pkg", pkg).query(Integer.class).single());
        refused(() -> start(OLD, total));
        assertEquals(List.of("RENDER_ALL_OPEN"), scenes.state(pkg, "SHOT01").blockers());

        assertEquals("SHOT01", renderOne(OLD, true));
        runs.advance(); runs.advance(); runs.advance();
        assertEquals(2, paid());
        assertEquals(List.of("READY", "QUEUED", "WAITING", "WAITING"), states());
        // Nothing may be locked while SHOTs are still being rendered.
        UUID first = UUID.fromString(runs.state(pkg).shots().getFirst().renderId());
        assertThrows(DataAccessException.class, () -> jdbc.sql("insert into episode_director_shot_lock(package_id,shot_key,render_id) values(:pkg,'SHOT01',:render)")
            .param("pkg", pkg).param("render", first).update());
        assertEquals(List.of("SHOT02", "SHOT03", "SHOT04"), renderUntilIdle(OLD));
        assertEquals("REVIEW", run());
        assertEquals(4, paid());
        assertTrue(compared.isEmpty());
        // The whole chain of predecessors is real: every SHOT started from the SHOT before it.
        assertEquals(3, jdbc.sql("""
            select count(*) from remotion_render r join remotion_render p on p.id::text=r.input_props->>'previousRenderId'
            where r.input_props->>'packageId'=:pkg and right(r.input_props->>'shotKey',1)::int=right(p.input_props->>'shotKey',1)::int+1
            """).param("pkg", pkg.toString()).query(Integer.class).single());

        // LOCK: only the Director, only the watched MP4s, only in order, only through the exact audited action.
        var watched = videos();
        UUID id = runId();
        assertEquals(0, jdbc.sql("select count(*) from episode_director_shot_lock where package_id=:pkg").param("pkg", pkg).query(Integer.class).single());
        assertThrows(DataAccessException.class, () -> jdbc.sql("insert into episode_director_shot_lock(package_id,shot_key,render_id) values(:pkg,'SHOT02',:render)")
            .param("pkg", pkg).param("render", watched.get(1)).update());
        var reversed = new ArrayList<>(watched); Collections.reverse(reversed);
        refused(() -> tx.execute(t -> runs.lock(pkg, new RenderAllService.LockRequest(id, reversed, true), audit("RENDER_ALL_LOCK"))));
        refused(() -> tx.execute(t -> runs.lock(pkg, new RenderAllService.LockRequest(id, watched, false), audit("RENDER_ALL_LOCK"))));
        refused(() -> tx.execute(t -> runs.lock(pkg, new RenderAllService.LockRequest(id, watched, true), audit("RENDER_ALL"))));
        signIn("someone-else");
        refused(() -> runs.state(pkg));
        refused(() -> tx.execute(t -> runs.lock(pkg, new RenderAllService.LockRequest(id, watched, true), audit("RENDER_ALL_LOCK"))));
        signIn("owner");
        var sealed = tx.execute(t -> runs.lock(pkg, new RenderAllService.LockRequest(id, watched, true), audit("RENDER_ALL_LOCK")));
        assertNull(sealed.run());
        assertEquals(List.of("LOCKED", "LOCKED", "LOCKED", "LOCKED"), states());
        assertEquals(watched, jdbc.sql("select render_id from universal_first_pass_locked_film_source where package_id=:pkg order by shot_key").param("pkg", pkg).query(UUID.class).list());
        // The same LOCK approved exactly one bounded join of exactly these MP4s.
        assertEquals(total, jdbc.sql("select a.maximum_frames from episode_director_first_pass_assembly_approval a join episode_director_film_job j on j.package_id=a.package_id and j.render_ids=a.render_ids and j.status='QUEUED' where a.package_id=:pkg")
            .param("pkg", pkg).query(Integer.class).single());
        jdbc.sql("update episode_director_film_job set status='READY'").update();
    }

    @Test void aFailureStopsTheSequenceAndNothingIsPaidAgainWithoutTheDirector() {
        worker(OLD, SHOTS);
        start(OLD, 9000);
        assertEquals("SHOT01", renderOne(OLD, true));
        assertEquals("SHOT02", renderOne(OLD, false));
        for (int i = 0; i < 4; i++) runs.advance();
        assertEquals("STOPPED", run());
        assertEquals("SHOT02 failed: Synthetic worker failure", runs.state(pkg).run().issue());
        assertEquals(2, paid());
        assertEquals(List.of("READY", "FAILED", "WAITING", "WAITING"), states());
        // A new approval keeps SHOT01 and pays only for the rest.
        var again = start(OLD, 3 * NEXT);
        assertEquals(3 * NEXT, again.run().maximumFrames());
        assertEquals(List.of("SHOT02", "SHOT03", "SHOT04"), renderUntilIdle(OLD));
        assertEquals("REVIEW", run());
        assertEquals(5, paid());
    }

    @Test void aCorrectionRendersOnlyThatShotAndTheNextOneWhenTheTransitionChanged() {
        worker(OLD, SHOTS);
        start(OLD, 9000);
        renderUntilIdle(OLD);
        var original = videos();
        refused(() -> start(OLD, 9000, "SHOT02"));
        worker(FIXED, SHOTS);
        assertTrue(runs.state(pkg).shots().stream().allMatch(RenderAllService.Shot::fixable));
        refused(() -> start(FIXED, NEXT, "SHOT02"));

        // The corrected SHOT02 ends on the same picture: SHOT03 and SHOT04 stay exactly as they are.
        assertEquals(2 * NEXT, start(FIXED, 2 * NEXT, "SHOT02").run().maximumFrames());
        assertEquals(List.of("SHOT02"), renderUntilIdle(FIXED));
        assertEquals("REVIEW", run());
        // Only the real cut after the correction was compared; SHOT04 still follows its own SHOT03.
        assertEquals(List.of("SHOT03"), compared.stream().map(this::shotOf).toList());
        var second = videos();
        assertEquals(original.get(0), second.get(0));
        assertNotEquals(original.get(1), second.get(1));
        assertEquals(original.subList(2, 4), second.subList(2, 4));
        assertEquals(5, paid());

        // Now the ending changes: SHOT03 follows by itself, SHOT04 is checked and kept.
        worker(OLD.replace('d', 'c'), SHOTS);
        transitions.put("SHOT03", new BigDecimal("21.7"));
        start(OLD.replace('d', 'c'), 2 * NEXT, "SHOT02");
        assertEquals(List.of("SHOT02", "SHOT03"), renderUntilIdle(OLD.replace('d', 'c')));
        assertEquals("REVIEW", run());
        var third = videos();
        assertNotEquals(second.get(2), third.get(2));
        assertEquals(original.get(3), third.get(3));
        assertEquals(7, paid());
        UUID id = runId();
        // A superseded MP4 can no longer be sealed by the common LOCK.
        refused(() -> tx.execute(t -> runs.lock(pkg, new RenderAllService.LockRequest(id, second, true), audit("RENDER_ALL_LOCK"))));
        tx.execute(t -> runs.lock(pkg, new RenderAllService.LockRequest(id, third, true), audit("RENDER_ALL_LOCK")));
        assertEquals(third, jdbc.sql("select render_id from universal_first_pass_locked_film_source where package_id=:pkg order by shot_key").param("pkg", pkg).query(UUID.class).list());
        jdbc.sql("update episode_director_film_job set status='READY'").update();
    }

    @Test void aChangeBeyondTheApprovalWaitsForANewOne() {
        worker(OLD, SHOTS);
        start(OLD, 9000);
        renderUntilIdle(OLD);
        worker(FIXED, SHOTS);
        transitions.put("SHOT03", new BigDecimal("20"));
        transitions.put("SHOT04", new BigDecimal("20"));
        start(FIXED, 2 * NEXT, "SHOT02");
        assertEquals(List.of("SHOT02", "SHOT03"), renderUntilIdle(FIXED));
        assertEquals("STOPPED", run());
        assertTrue(runs.state(pkg).run().issue().startsWith("SHOT04 no longer starts from the last frame"));
        assertEquals(List.of("READY", "READY", "READY", "WAITING"), states());
        refused(() -> tx.execute(t -> runs.lock(pkg, new RenderAllService.LockRequest(runId(), List.of(), true), audit("RENDER_ALL_LOCK"))));
        start(FIXED, NEXT);
        assertEquals(List.of("SHOT04"), renderUntilIdle(FIXED));
        assertEquals("REVIEW", run());
        assertEquals(7, paid());
    }

    @Test void stopCloseAndAChangedVoiceNeverStartAnotherShot() {
        worker(OLD, SHOTS);
        start(OLD, 9000);
        runs.advance();
        assertEquals(1, paid());
        UUID id = runId();
        tx.execute(t -> runs.stop(pkg, new RenderAllService.RunRequest(id)));
        // The SHOT that was already started finishes; nothing follows it.
        refused(() -> tx.execute(t -> runs.close(pkg, new RenderAllService.RunRequest(id))));
        assertEquals("SHOT01", renderOne(OLD, true));
        runs.advance();
        assertEquals(1, paid());
        // A new Take after approval: the finished SHOT no longer counts and the next approval renders it again.
        start(OLD, 3 * NEXT);
        voice("SHOT02", 2);
        runs.advance();
        assertEquals("STOPPED", run());
        assertEquals("The approved voice of SHOT02 changed.", runs.state(pkg).run().issue());
        assertEquals(1, paid());
        start(OLD, 3 * NEXT);
        renderUntilIdle(OLD);
        assertEquals("REVIEW", run());
        voice("SHOT03", 2);
        assertEquals(List.of("READY", "READY", "WAITING", "READY"), states());
        var now = jdbc.sql("select x.render_id from render_all_shot x join episode_package_shot s on s.id=x.shot_id where x.run_id=:run order by s.shot_index").param("run", runId()).query(UUID.class).list();
        refused(() -> tx.execute(t -> runs.lock(pkg, new RenderAllService.LockRequest(runId(), now, true), audit("RENDER_ALL_LOCK"))));
        tx.execute(t -> runs.close(pkg, new RenderAllService.RunRequest(runId())));
        assertEquals("NONE", run());
        // Back on the single-SHOT path: SHOT01 is rendered and can be locked there as before.
        assertEquals(List.of(), scenes.state(pkg, "SHOT01").blockers());
        assertEquals(List.of("APPROVED_VOICE_AND_LOCKED_PREDECESSORS_REQUIRED"), scenes.state(pkg, "SHOT02").blockers());
    }

    @Test void theRunnerWaitsForTheWorkerAndStopsOnADifferentOne() {
        worker(OLD, SHOTS);
        start(OLD, 9000);
        jdbc.sql("update episode_factory_worker_capability set last_heartbeat_at=now()-interval '10 minutes'").update();
        runs.advance(); runs.advance();
        assertEquals("RUNNING", run());
        assertEquals(0, paid());
        worker(FIXED, SHOTS);
        runs.advance();
        assertEquals("STOPPED", run());
        assertEquals("The scenes on the render worker changed.", runs.state(pkg).run().issue());
        assertEquals(0, paid());
        start(FIXED, 9000);
        doThrow(new StorageHealthService.StorageLimitException("full")).when(storage).requireRenderHeadroom();
        runs.advance();
        assertEquals("Storage is almost full. No SHOT was started.", runs.state(pkg).run().issue());
        assertEquals(0, paid());
        assertEquals(0, jdbc.sql("select count(*) from remotion_render where status in ('QUEUED','RUNNING')").query(Integer.class).single());
    }

    @Test void aFailureThatDoesNotPassIsReportedInsteadOfRetriedForEver() {
        worker(OLD, SHOTS);
        start(OLD, 9000);
        doThrow(new IllegalStateException("broken")).when(storage).requireRenderHeadroom();
        for (int i = 1; i < RenderAllService.MAX_TEMPORARY_FAILURES; i++) runs.advance();
        assertEquals("RUNNING", run());
        runs.advance();
        assertEquals("STOPPED", run());
        assertEquals("MediaOS could not prepare the next SHOT. Nothing was started. Continue to try again.", runs.state(pkg).run().issue());
        assertEquals(0, paid());
    }

    /** The application role may not read the WAL directory. That must not abort the transaction that queues a SHOT. */
    @Test void theStorageCheckWorksInsideATransactionOfAnOrdinaryDatabaseUser() {
        var snapshot = tx.execute(t -> new StorageHealthService(jdbc).snapshot());
        assertEquals(Boolean.TRUE.equals(jdbc.sql("select has_function_privilege('pg_ls_waldir()','execute')").query(Boolean.class).single()),
            snapshot.walMeasured());
        assertTrue(snapshot.estimatedPercent() > 0);
    }

    @Test void theDatabaseItselfLimitsTheApproval() {
        worker(OLD, SHOTS);
        start(OLD, 9000);
        runs.advance();
        UUID id = runId();
        assertEquals("SHOT01", renderOne(OLD, true));
        for (String change : List.of("maximum_frames=180000", "source_commit=repeat('a',40)", "state='LOCKED'", "state='CLOSED'"))
            assertThrows(DataAccessException.class, () -> jdbc.sql("update render_all_run set " + change + " where id=:id").param("id", id).update(), change);
        assertThrows(DataAccessException.class, () -> jdbc.sql("delete from render_all_run where id=:id").param("id", id).update());
        assertThrows(DataAccessException.class, () -> jdbc.sql("update render_all_shot set approved=not approved where run_id=:id").param("id", id).update());
        // A second paid render of the same SHOT under the same approval is impossible, whatever the code does.
        UUID audit = jdbc.sql("select audit_id from render_all_run where id=:id").param("id", id).query(UUID.class).single();
        String actor = jdbc.sql("select actor_id from render_all_run where id=:id").param("id", id).query(String.class).single();
        var cues = List.<Map<String, Object>>of(Map.of("beatId", "beat-1", "anchor", "The approved narration", "startFrame", 1, "endFrame", FIRST));
        assertThrows(DataAccessException.class, () -> tx.execute(t -> scenes.insert(shot("SHOT01"), actor, UUID.randomUUID(), audit, id, OLD, cues, FIRST, FIRST)));
        // Nor can the single-SHOT path slip in with its own approval while the run is open.
        UUID single = audit("SHOTS_SHOT01_SCENE_RENDER");
        assertThrows(DataAccessException.class, () -> tx.execute(t -> scenes.insert(shot("SHOT01"), actor, UUID.randomUUID(), single, null, OLD, cues, FIRST, FIRST)));
        assertEquals(1, paid());
    }
}
