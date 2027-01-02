package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Every real migration, the real voice studio, cue verifier, ffprobe and ffmpeg. Only ElevenLabs and the bucket are stand-ins. */
@EnabledIfEnvironmentVariable(named = "CI_POSTGRES_URL", matches = ".+")
class VoiceAllPostgresTest {
    private static final int SHOTS = 3;
    private static final String NARRATION = "You open one link. Nothing looks wrong, and that is the whole idea of this attack.";
    private static String schema;
    private static JdbcTemplate root;
    private static DriverManagerDataSource ds;
    private static byte[] mp3;

    private final MediaObjectStore objects = mock(MediaObjectStore.class);
    private final ElevenLabsTextToSpeechService eleven = mock(ElevenLabsTextToSpeechService.class);
    private final List<String> sent = new ArrayList<>();
    private final Map<String, RuntimeException> failures = new HashMap<>();
    private Runnable whileSending = () -> {};
    private JdbcClient jdbc;
    private TransactionTemplate tx;
    private EpisodePackageVoiceStudioService studio;
    private VoiceAllService voices;
    private UUID pkg, episode;
    private String key;

    @BeforeAll static void migrate() throws Exception {
        String url = System.getenv("CI_POSTGRES_URL");
        schema = "voice_all_" + UUID.randomUUID().toString().replace("-", "");
        root = new JdbcTemplate(new DriverManagerDataSource(url, "media_os", "media_os"));
        root.execute("create schema " + schema);
        ds = new DriverManagerDataSource(url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema, "media_os", "media_os");
        Flyway.configure().dataSource(ds).schemas(schema).load().migrate();
        Path folder = Files.createTempDirectory("voice-all-test");
        Ep004LosslessFilmAssembler.run(List.of("ffmpeg", "-hide_banner", "-loglevel", "error", "-f", "lavfi", "-i",
            "aevalsrc='0.3*sin(900*t)*lt(t,7.6)':s=44100:d=8", "-b:a", "128k", "-y", folder.resolve("v.mp3").toString()), folder.resolve("log"), 30);
        mp3 = Files.readAllBytes(folder.resolve("v.mp3"));
    }
    @AfterAll static void drop() { root.execute("drop schema " + schema + " cascade"); }
    @AfterEach void signOut() { SecurityContextHolder.clearContext(); voices.close(); }

    private static void signIn(String subject) {
        Jwt jwt = Jwt.withTokenValue("test").header("alg", "none").claim("iss", "https://voice.test").subject(subject).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_DIRECTOR"))));
    }

    private static Map<String, Object> alignment(String text) {
        var characters = new ArrayList<String>(); var starts = new ArrayList<Double>(); var ends = new ArrayList<Double>();
        double step = 7.5 / text.length();
        for (int i = 0; i < text.length(); i++) { characters.add(text.substring(i, i + 1)); starts.add(i * step); ends.add((i + 1) * step); }
        return Map.of("alignment", Map.of("characters", characters, "character_start_times_seconds", starts, "character_end_times_seconds", ends));
    }

    @BeforeEach void episode() {
        jdbc = JdbcClient.create(ds);
        var manager = new DataSourceTransactionManager(ds);
        tx = new TransactionTemplate(manager);
        var bucket = new HashMap<String, byte[]>();
        when(objects.writable()).thenReturn(true);
        when(objects.uploadVerified(any(), any(), any())).thenAnswer(call -> {
            byte[] audio = call.getArgument(1); bucket.put(call.getArgument(0), audio);
            return new MediaObjectStore.Stored(call.getArgument(0), sha(audio), audio.length);
        });
        when(objects.downloadVerified(any(), any(), anyLong())).thenAnswer(call -> bucket.get(call.<String>getArgument(0)));
        when(eleven.configured()).thenReturn(true);
        when(eleven.modelId()).thenReturn("eleven_v4");
        when(eleven.generate(any(), any(), any(), any(), anyMap(), any())).thenAnswer(call -> {
            String shot = call.getArgument(0), text = call.getArgument(1);
            sent.add(shot);
            whileSending.run();
            if (failures.containsKey(shot)) throw new IllegalStateException("ElevenLabs TTS generation failed", failures.get(shot));
            return new ElevenLabsTextToSpeechService.GenerationResult(mp3, "audio/mpeg", "v.mp3", "voice", "eleven_v4", "mp3_44100_128",
                "request-" + sent.size(), alignment("[calm] " + text));
        });
        studio = new EpisodePackageVoiceStudioService(jdbc, eleven, mock(Ep002VoiceIdentityGuard.class), new EpisodePackageAudioDurationProbe(),
            new VoiceSoundCheck(), objects, new ObjectMapper(), manager, true);
        voices = new VoiceAllService(jdbc, studio, new EpisodePackageCueTimingVerifier(new ObjectMapper()), manager);
        signIn("owner");
        jdbc.sql("update voice_all_run set state='STOPPED' where state='RUNNING'").update();
        pkg = UUID.randomUUID(); episode = UUID.randomUUID();
        key = "EP" + (100 + jdbc.sql("select count(*) from episode_package_import").query(Integer.class).single());
        UUID project = UUID.randomUUID();
        jdbc.sql("insert into project(id,name,slug,status) values(:id,'fixture',:slug,'ACTIVE')").param("id", project).param("slug", project.toString()).update();
        jdbc.sql("insert into episode(id,project_id,episode_number,title,current_stage,status) values(:id,:p,:key,'Voice all fixture','VISUAL','DRAFT')")
            .param("id", episode).param("p", project).param("key", key).update();
        var stories = IntStream.rangeClosed(1, SHOTS).mapToObj(i -> "{\"shotKey\":\"SHOT0" + i + "\",\"visualBeats\":[{\"beatId\":\"B1\",\"cueAnchor\":\"You open one link\"},{\"beatId\":\"B2\",\"cueAnchor\":\"the whole idea\"}]}").toList();
        String source = "{\"sourceApproval\":{\"script\":\"DIRECTOR_APPROVED\",\"visualStoryline\":\"DIRECTOR_APPROVED\"},\"shots\":[" + String.join(",", stories) + "]}";
        jdbc.sql("""
            insert into episode_package_import(id,request_id,episode_key,title,schema_version,source_file_name,source_sha256,
                original_source_text,source_document,shot_count,beat_count,director_issuer,director_subject,preflight_audit_id)
            values(:id,gen_random_uuid(),:key,'Voice all','mediaos.episode-package.v1','fixture.json',:hash,:source,cast(:source as jsonb),
                :shots,:shots,'https://voice.test','owner',gen_random_uuid())
            """).param("id", pkg).param("key", key).param("hash", EpisodePackageValidator.sha256(source)).param("source", source).param("shots", SHOTS).update();
        for (int i = 1; i <= SHOTS; i++) {
            UUID shot = UUID.randomUUID();
            jdbc.sql("""
                insert into episode_package_shot(id,package_id,shot_key,shot_index,title,original_narration,original_voice_direction,original_visual_story,editorial_seconds)
                values(:shot,:pkg,:key,:idx,'Shot title',:narration,'Natural documentary voice',cast(:story as jsonb),5)
                """).param("shot", shot).param("pkg", pkg).param("key", "SHOT0" + i).param("idx", i).param("narration", NARRATION).param("story", stories.get(i - 1)).update();
            revise("SHOT0" + i, 1, NARRATION);
        }
    }
    private static String sha(byte[] audio) {
        try { return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(audio)); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private UUID shot(String shotKey) {
        return jdbc.sql("select id from episode_package_shot where package_id=:pkg and shot_key=:key").param("pkg", pkg).param("key", shotKey).query(UUID.class).single();
    }
    private void revise(String shotKey, int revision, String narration) {
        jdbc.sql("insert into episode_package_shot_revision(id,shot_id,revision,narration,voice_direction,actor_issuer,actor_subject) values(gen_random_uuid(),:shot,:revision,:narration,'Natural documentary voice','https://voice.test','owner')")
            .param("shot", shot(shotKey)).param("revision", revision).param("narration", narration).update();
    }
    private UUID audit(String suffix) {
        UUID audit = UUID.randomUUID();
        jdbc.sql("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed) values(:id,:ep,'ALL',:action,0,'[]',true)")
            .param("id", audit).param("ep", episode).param("action", ("POST__API_V1_EPISODE_PACKAGES_" + pkg.toString().replace('-', '_') + "_" + suffix).toUpperCase(Locale.ROOT)).update();
        return audit;
    }
    private VoiceAllService.State start(int characters, String... fixes) {
        UUID audit = audit("VOICE_ALL");
        return tx.execute(t -> voices.start(pkg, new VoiceAllService.StartRequest(UUID.randomUUID(), List.of(fixes), characters, true), audit));
    }
    private VoiceAllService.State state() { return voices.state(pkg); }
    private List<String> states() { return state().shots().stream().map(VoiceAllService.Shot::state).toList(); }
    private String run() { return state().run().state(); }
    private UUID runId() { return UUID.fromString(state().run().id()); }
    /** The runner has no signed-in user; everything must come from the stored approval. */
    private void process() {
        UUID run = runId();
        SecurityContextHolder.clearContext();
        voices.process(run);
        signIn("owner");
    }
    private VoiceAllService.ApproveRequest heard() {
        return new VoiceAllService.ApproveRequest(state().shots().stream().map(s -> new VoiceAllService.Choice(s.shotKey(), UUID.fromString(s.takeId()))).toList(), true);
    }
    private int choices() {
        return jdbc.sql("select count(*) from episode_package_voice_choice c join episode_package_shot s on s.id=c.shot_id where s.package_id=:pkg")
            .param("pkg", pkg).query(Integer.class).single();
    }
    private int renderable() { return jdbc.sql("select count(*) from first_pass_shot_voice where package_id=:pkg").param("pkg", pkg).query(Integer.class).single(); }
    private static void refused(org.junit.jupiter.api.function.Executable action) { assertThrows(ResponseStatusException.class, action); }

    @Test void oneApprovalGeneratesEveryVoiceAndOneApprovalAcceptsThem() {
        assertEquals(List.of("MISSING", "MISSING", "MISSING"), states());
        int total = state().shots().stream().mapToInt(VoiceAllService.Shot::characters).sum();
        assertEquals(SHOTS * (SlowNaturalVoicePrompt.plan(NARRATION, "eleven_v4").text().length() + "[calm, conversational, confident] ".length()), total);
        refused(() -> start(total - 1));
        refused(() -> tx.execute(t -> voices.start(pkg, new VoiceAllService.StartRequest(UUID.randomUUID(), List.of(), total, false), audit("VOICE_ALL"))));
        assertThrows(DataAccessException.class, () -> tx.execute(t -> voices.start(pkg,
            new VoiceAllService.StartRequest(UUID.randomUUID(), List.of(), total, true), audit("RENDER_ALL"))));
        signIn("someone-else");
        refused(() -> voices.state(pkg));
        signIn("owner");

        UUID audit = audit("VOICE_ALL");
        var request = new VoiceAllService.StartRequest(UUID.randomUUID(), List.of(), total, true);
        tx.execute(t -> voices.start(pkg, request, audit));
        // A lost response or a second click returns the same approval.
        tx.execute(t -> voices.start(pkg, request, audit));
        assertEquals(1, jdbc.sql("select count(*) from voice_all_run where package_id=:pkg").param("pkg", pkg).query(Integer.class).single());
        refused(() -> start(total));
        assertEquals(List.of("WAITING", "WAITING", "WAITING"), states());
        process();
        assertEquals(List.of("SHOT01", "SHOT02", "SHOT03"), sent);
        assertEquals("FINISHED", run());
        // Generated is not approved: nothing may render before the Director's own decision.
        assertEquals(List.of("READY", "READY", "READY"), states());
        assertEquals(0, choices());
        assertEquals(0, renderable());
        assertEquals(List.of(), state().shots().getFirst().takes().getFirst().warnings());
        voices.process(runId()); voices.advance();
        assertEquals(3, sent.size());

        var heard = heard();
        refused(() -> voices.approve(pkg, heard, audit("VOICE_ALL")));
        refused(() -> voices.approve(pkg, new VoiceAllService.ApproveRequest(heard.voices(), false), audit("VOICE_ALL_APPROVE")));
        refused(() -> voices.approve(pkg, new VoiceAllService.ApproveRequest(heard.voices().subList(0, 2), true), audit("VOICE_ALL_APPROVE")));
        signIn("someone-else");
        refused(() -> voices.approve(pkg, heard, audit("VOICE_ALL_APPROVE")));
        signIn("owner");
        assertEquals(0, choices());
        voices.approve(pkg, heard, audit("VOICE_ALL_APPROVE"));
        assertEquals(List.of("APPROVED", "APPROVED", "APPROVED"), states());
        assertEquals(3, choices());
        assertEquals(3, renderable());
        verify(objects, times(3)).downloadVerified(any(), any(), anyLong());
        refused(() -> voices.approve(pkg, heard, audit("VOICE_ALL_APPROVE")));
        refused(() -> start(total));
    }

    @Test void oneVoiceCanBeGeneratedAgainAndTheDirectorMayKeepTheOldOne() {
        start(60000); process();
        voices.approve(pkg, heard(), audit("VOICE_ALL_APPROVE"));
        String old = state().shots().get(1).takeId();
        int one = state().shots().get(1).characters();
        refused(() -> start(one - 1, "SHOT02"));
        start(one, "SHOT02"); process();
        assertEquals(List.of("SHOT01", "SHOT02", "SHOT03", "SHOT02"), sent);
        assertEquals(List.of("APPROVED", "READY", "APPROVED"), states());
        assertEquals(2, state().shots().get(1).takes().size());
        assertNotEquals(old, state().shots().get(1).takeId());
        // Nobody replaced the approved voice yet.
        assertEquals(old, jdbc.sql("select voice_take_id::text from first_pass_shot_voice where package_id=:pkg and shot_key='SHOT02'").param("pkg", pkg).query(String.class).single());
        var keep = state().shots().stream().map(s -> new VoiceAllService.Choice(s.shotKey(), UUID.fromString("SHOT02".equals(s.shotKey()) ? old : s.takeId()))).toList();
        voices.approve(pkg, new VoiceAllService.ApproveRequest(keep, true), audit("VOICE_ALL_APPROVE"));
        assertEquals(List.of("APPROVED", "APPROVED", "APPROVED"), states());
        assertEquals(old, state().shots().get(1).takeId());
        assertEquals(4, choices());
    }

    @Test void aRefusedRequestStopsAndANewApprovalContinuesWithTheRest() {
        failures.put("SHOT02", HttpClientErrorException.create(HttpStatus.UNAUTHORIZED, "no", new org.springframework.http.HttpHeaders(),
            "{\"detail\":{\"status\":\"quota_exceeded\",\"message\":\"secret text\"}}".getBytes(), StandardCharsets.UTF_8));
        start(60000); process();
        assertEquals("STOPPED", run());
        assertEquals("ElevenLabs refused SHOT02 (quota exceeded). No voice was made.", state().run().issue());
        assertEquals(List.of("READY", "MISSING", "MISSING"), states());
        process();
        assertEquals(List.of("SHOT01", "SHOT02"), sent);
        refused(() -> voices.approve(pkg, new VoiceAllService.ApproveRequest(List.of(), true), audit("VOICE_ALL_APPROVE")));
        failures.clear();
        start(60000); process();
        assertEquals(List.of("SHOT01", "SHOT02", "SHOT02", "SHOT03"), sent);
        assertEquals(List.of("READY", "READY", "READY"), states());
    }

    @Test void anUnknownOutcomeIsNeverPaidAgain() {
        failures.put("SHOT01", new IllegalStateException("connection lost"));
        start(60000); process(); process();
        assertEquals("STOPPED", run());
        assertTrue(state().run().issue().contains("may already be charged"));
        var first = state().shots().getFirst();
        assertEquals("MISSING", first.state());
        assertEquals(0, first.characters());
        assertNotNull(first.blocker());
        refused(() -> start(60000, "SHOT01"));
        // The other SHOTs are not held back.
        failures.clear();
        start(60000); process();
        assertEquals(List.of("SHOT01", "SHOT02", "SHOT03"), sent);
        assertEquals(List.of("MISSING", "READY", "READY"), states());
    }

    @Test void stopFinishesThePaidShotAndStartsNoOther() {
        start(60000);
        UUID run = runId();
        whileSending = () -> { signIn("owner"); assertEquals("GENERATING", state().shots().getFirst().state()); tx.execute(t -> voices.stop(pkg, new VoiceAllService.RunRequest(run))); };
        process();
        assertEquals(List.of("SHOT01"), sent);
        assertEquals(List.of("READY", "MISSING", "MISSING"), states());
        assertEquals("Stopped by the Director.", state().run().issue());
    }

    @Test void aChangedTextIsNeverSentAndAnInterruptedRequestIsNotRepeated() {
        start(60000);
        revise("SHOT01", 2, NARRATION + " Now it is different.");
        process();
        assertEquals(List.of(), sent);
        assertEquals("STOPPED", run());
        assertTrue(state().run().issue().startsWith("SHOT01 was not sent."));

        start(60000);
        // The server died while ElevenLabs was answering.
        jdbc.sql("""
            insert into episode_package_voice_request(request_id,shot_id,revision,narration_sha256,actor_issuer,actor_subject,status)
            select voice_request_id,shot_id,revision,narration_sha256,'https://voice.test','owner','IN_FLIGHT' from voice_all_shot where run_id=:run and shot_id=:shot
            """).param("run", runId()).param("shot", shot("SHOT01")).update();
        process();
        assertEquals("RUNNING", run());
        jdbc.sql("update episode_package_voice_request set started_at=now()-interval '7 minutes' where shot_id=:shot").param("shot", shot("SHOT01")).update();
        process();
        assertEquals("STOPPED", run());
        assertEquals(List.of(), sent);
    }

    @Test void aStorageFailureSendsNothingAndStopsAfterAMinute() {
        start(60000);
        doThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "bucket")).when(objects).verifyPreflightBeforePaid();
        for (int i = 1; i < VoiceAllService.MAX_TEMPORARY_FAILURES; i++) process();
        assertEquals("RUNNING", run());
        process();
        assertEquals("STOPPED", run());
        assertEquals(List.of(), sent);
        assertEquals(0, jdbc.sql("select count(*) from episode_package_voice_request q join episode_package_shot s on s.id=q.shot_id where s.package_id=:pkg").param("pkg", pkg).query(Integer.class).single());
    }

    @Test void aVoiceThatCannotCarryItsAnimationsCannotBeApproved() {
        when(eleven.generate(eq("SHOT03"), any(), any(), any(), anyMap(), any())).thenReturn(new ElevenLabsTextToSpeechService.GenerationResult(
            mp3, "audio/mpeg", "v.mp3", "voice", "eleven_v4", "mp3_44100_128", "x", alignment("Something else entirely was said here.")));
        start(60000); process();
        assertEquals(List.of("CUES_NOT_FOUND"), state().shots().get(2).takes().getFirst().warnings());
        refused(() -> voices.approve(pkg, heard(), audit("VOICE_ALL_APPROVE")));
        assertEquals(0, choices());
    }

    @Test void theApprovedListCannotBeChangedOrExtendedInTheDatabase() {
        start(60000);
        UUID run = runId();
        for (String sql : List.of("update voice_all_shot set characters=characters+1 where run_id=:run", "delete from voice_all_shot where run_id=:run",
            "update voice_all_run set maximum_characters=60000 where id=:run", "delete from voice_all_run where id=:run"))
            assertThrows(DataAccessException.class, () -> jdbc.sql(sql).param("run", run).update(), sql);
        jdbc.sql("update voice_all_run set state='STOPPED' where id=:run").param("run", run).update();
        assertThrows(DataAccessException.class, () -> jdbc.sql("update voice_all_run set state='RUNNING' where id=:run").param("run", run).update());
    }

    @Test void aServerWithoutThePaidGateOffersNothing() {
        var closed = new VoiceAllService(jdbc, new EpisodePackageVoiceStudioService(jdbc, eleven, mock(Ep002VoiceIdentityGuard.class),
            new EpisodePackageAudioDurationProbe(), new VoiceSoundCheck(), objects, new ObjectMapper(), new DataSourceTransactionManager(ds), false),
            new EpisodePackageCueTimingVerifier(new ObjectMapper()), new DataSourceTransactionManager(ds));
        assertTrue(closed.state(pkg).shots().stream().allMatch(s -> s.characters() == 0 && s.blocker() != null));
        closed.close();
    }
}
