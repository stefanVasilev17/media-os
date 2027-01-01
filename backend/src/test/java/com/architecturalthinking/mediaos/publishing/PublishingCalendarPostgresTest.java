package com.architecturalthinking.mediaos.publishing;

import com.architecturalthinking.mediaos.workflow.EpisodeDistributionService;
import com.architecturalthinking.mediaos.workflow.EpisodeReelService;
import com.architecturalthinking.mediaos.workflow.MediaObjectStore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** The real SQL and the real HTTP clients against a local stand-in for DEV and YouTube. Nothing leaves this machine. */
@EnabledIfEnvironmentVariable(named = "CI_POSTGRES_URL", matches = ".+")
class PublishingCalendarPostgresTest {
    private static final UUID PKG = UUID.fromString("aaaaaaaa-0000-4000-8000-000000000001"), OTHER = UUID.fromString("aaaaaaaa-0000-4000-8000-000000000002");
    private static final UUID FILM = UUID.randomUUID(), RENDER = UUID.randomUUID(), REEL = UUID.randomUUID();
    private static final byte[] MP4 = new byte[300_000];
    static { new java.util.Random(7).nextBytes(MP4); }
    private static final String MASTER = "a".repeat(64), CLIP = "b".repeat(64), VERTICAL = hash(MP4);
    private static final String BODY = "Subtitle: What a restart does not fix.\n\nThis article was written with AI assistance and reviewed by the author.\n\n" + "A substantive example. ".repeat(80);

    private final ObjectMapper mapper = new ObjectMapper();
    private final List<String> calls = new ArrayList<>();
    private final List<JsonNode> devPosts = new ArrayList<>(), opened = new ArrayList<>();
    private String devMode = "ok", putMode = "ok", privacy = "private";
    private boolean devLive, refreshDead;
    private int stored;
    private HttpServer server;
    private JdbcTemplate root, sql;
    private String schema;
    private JdbcClient jdbc;
    private TransactionTemplate tx;
    private EpisodeDistributionService articles;
    private PublishingCalendarService calendar;
    private PublishingRunner runner;

    private static String hash(byte[] bytes) {
        try { return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
    private static void signIn(String subject) {
        Jwt jwt = Jwt.withTokenValue("test").header("alg", "none").claim("iss", "https://calendar.test").subject(subject).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_DIRECTOR"))));
    }

    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::platform);
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort(), url = System.getenv("CI_POSTGRES_URL");
        schema = "calendar_" + UUID.randomUUID().toString().replace("-", "");
        root = new JdbcTemplate(new DriverManagerDataSource(url, "media_os", "media_os"));
        root.execute("create schema " + schema);
        var ds = new DriverManagerDataSource(url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema, "media_os", "media_os");
        sql = new JdbcTemplate(ds);
        jdbc = JdbcClient.create(ds);
        tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        sql.execute("create table episode_package_import(id uuid primary key,episode_key text,shot_count int,director_issuer text,director_subject text,imported_at timestamptz default now())");
        for (String table : List.of("episode_director_film", "episode_director_first_pass_film"))
            sql.execute("create table " + table + "(package_id uuid primary key,film_id uuid,object_key text,sha256 varchar(64),byte_count bigint,shot_count int,render_ids text,duration_in_frames int)");
        sql.execute("create table episode_director_shot_lock(package_id uuid,shot_key text,render_id uuid)");
        sql.execute("create table episode_director_film_job(package_id uuid,status text)");
        sql.execute("create table episode_package_shot(package_id uuid,shot_key text,title text)");
        sql.execute("create table remotion_render(id uuid primary key,duration_in_frames int,status text,fps int,input_props jsonb default '{}'::jsonb)");
        sql.execute("create table episode_publishing_revision(package_id uuid,field_key text,field_value text,revision int,state text,master_sha256 text,recorded_at timestamptz default now())");
        // Production knows which episodes use the shared scene path. Here: every episode that has such a film.
        sql.execute("create function universal_first_pass_package(pkg uuid) returns boolean language sql stable as $$select exists(select 1 from episode_director_first_pass_film where package_id=pkg)$$");
        sql.update("insert into episode_package_import(id,episode_key,shot_count,director_issuer,director_subject) values(?,?,1,?,?),(?,?,1,?,?)",
                PKG, "EP00722", "https://calendar.test", "owner", OTHER, "EP900", "https://calendar.test", "other");
        sql.update("insert into episode_director_shot_lock values(?,?,?)", PKG, "SHOT01", RENDER);
        sql.update("insert into remotion_render(id,duration_in_frames,status,fps) values(?,900,'SUCCEEDED',30)", RENDER);
        sql.update("insert into episode_package_shot values(?,?,?)", PKG, "SHOT01", "Shot one");
        // EP00722 has only the newer kind of film. Before V190 the studios could not see it.
        sql.update("insert into episode_director_first_pass_film values(?,?,?,?,?,?,?,?)", PKG, FILM, "film", MASTER, 5000L, 1, RENDER.toString(), 900);
        for (String file : List.of("V133__direct_episode_reels", "V134__distribution_editorial_studio", "V137__vertical_reel_packaging", "V138__vertical_reel_v2", "V139__shorts_publishing"))
            new ResourceDatabasePopulator(new ClassPathResource("db/migration/" + file + ".sql")).execute(ds);
        sql.execute(new ClassPathResource("db/migration/V190__publishing_calendar.sql").getContentAsString(StandardCharsets.UTF_8));
        sql.update("""
                insert into episode_reel(id,package_id,film_id,master_sha256,title,start_frame,end_frame,state,method,object_key,sha256,byte_count,audit_id,actor,locked_at)
                values(?,?,?,?,'Prime numbers',0,900,'LOCKED','STREAM_COPY','clip',?,2000,?,'test',now())""", REEL, PKG, FILM, MASTER, CLIP, UUID.randomUUID());
        sql.update("""
                insert into episode_reel_vertical(reel_id,source_sha256,template_version,state,object_key,sha256,byte_count,audit_id,actor,locked_at)
                values(?,?,'AT_VERTICAL_V2','LOCKED','vertical',?,?,?,'test',now())""", REEL, CLIP, VERTICAL, (long) MP4.length, UUID.randomUUID());
        var store = mock(MediaObjectStore.class);
        doAnswer(call -> { call.<OutputStream>getArgument(5).write(MP4); return null; }).when(store).streamVideoRange(any(), any(), anyLong(), anyLong(), anyLong(), any());
        var reels = new EpisodeReelService(jdbc, store);
        articles = new EpisodeDistributionService(jdbc);
        var dev = new DevClient(mapper, base, "dev-test-key");
        var youtube = new YouTubeClient(mapper, "client", "secret", "https://mediaos.test", base, base, base + "/consent");
        var crypto = new PublishingCrypto(Base64.getEncoder().encodeToString(new byte[32]));
        calendar = new PublishingCalendarService(jdbc, mapper, reels, articles, dev, youtube, crypto);
        runner = new PublishingRunner(jdbc, calendar, reels, articles, store, dev, youtube, crypto);
        signIn("owner");
    }

    @AfterEach void stop() {
        SecurityContextHolder.clearContext();
        server.stop(0);
        root.execute("drop schema " + schema + " cascade");
    }

    // ---- The stand-in platforms

    private void platform(HttpExchange x) throws IOException {
        String path = x.getRequestURI().getPath(), query = String.valueOf(x.getRequestURI().getRawQuery());
        calls.add(x.getRequestMethod() + " " + path);
        byte[] body = x.getRequestBody().readAllBytes();
        switch (path) {
            case "/api/users/me" -> reply(x, devMode.equals("bad-key") ? 401 : 200, "{\"username\":\"director\"}");
            case "/api/articles/me/all" -> reply(x, 200, devLive ? "[{\"id\":9,\"title\":\"Restarting is not recovery\",\"url\":\"https://dev.to/director/restarting-1\",\"published\":true}]" : "[]");
            case "/api/articles" -> {
                assertEquals("dev-test-key", x.getRequestHeaders().getFirst("api-key"));
                devPosts.add(mapper.readTree(body).path("article"));
                switch (devMode) {
                    case "busy" -> reply(x, 429, "{}");
                    case "lost" -> reply(x, 502, "bad gateway");
                    case "lost-but-live" -> { devLive = true; reply(x, 502, "bad gateway"); }
                    case "refused" -> reply(x, 422, "{\"error\":\"Tag is banned\"}");
                    default -> { devLive = true; reply(x, 201, "{\"id\":9,\"url\":\"https://dev.to/director/restarting-1\",\"published_at\":\"2027-01-02T10:00:00Z\"}"); }
                }
            }
            case "/token" -> {
                String form = URLDecoder.decode(new String(body, StandardCharsets.UTF_8), StandardCharsets.UTF_8);
                if (refreshDead) { reply(x, 400, "{\"error\":\"invalid_grant\"}"); return; }
                if (form.contains("grant_type=authorization_code")) assertTrue(form.contains("code_verifier="));
                reply(x, 200, "{\"access_token\":\"access\",\"refresh_token\":\"refresh-secret\",\"scope\":\"" + YouTubeClient.UPLOAD_SCOPE + " " + YouTubeClient.READ_SCOPE + "\"}");
            }
            case "/revoke" -> reply(x, 200, "{}");
            case "/youtube/v3/channels" -> reply(x, 200, "{\"items\":[{\"id\":\"UC1\",\"snippet\":{\"title\":\"Architectural Thinking\"}}]}");
            case "/youtube/v3/videos" -> reply(x, 200, "{\"items\":[{\"status\":{\"privacyStatus\":\"" + privacy + "\",\"uploadStatus\":\"processed\"}}]}");
            case "/upload/youtube/v3/videos" -> {
                if (x.getRequestMethod().equals("POST")) {
                    opened.add(mapper.readTree(body));
                    x.getResponseHeaders().add("Location", "http://127.0.0.1:" + server.getAddress().getPort() + "/upload/youtube/v3/videos?uploadType=resumable&upload_id=s1");
                    reply(x, 200, "");
                    return;
                }
                assertTrue(query.contains("upload_id=s1"));
                String range = x.getRequestHeaders().getFirst("Content-Range");
                if (!range.startsWith("bytes */")) {
                    assertTrue(range.startsWith("bytes " + stored + "-"), range);
                    if (putMode.equals("cut")) { stored = 100_000; putMode = "ok"; reply(x, 503, ""); return; }
                    if (putMode.equals("down")) { reply(x, 503, ""); return; }
                    assertEquals(MP4.length - stored, body.length);
                    stored = MP4.length;
                    if (putMode.equals("done-but-silent")) { putMode = "down-for-now"; reply(x, 503, ""); return; }
                }
                if (putMode.equals("down-for-now") || putMode.equals("down")) { reply(x, 503, ""); return; }
                if (stored == MP4.length) { reply(x, 200, "{\"id\":\"vid12345678\"}"); return; }
                if (stored > 0) x.getResponseHeaders().add("Range", "bytes=0-" + (stored - 1));
                reply(x, 308, "");
            }
            default -> reply(x, 404, "{}");
        }
    }
    private static void reply(HttpExchange x, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        x.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) x.getResponseBody().write(bytes);
        x.close();
    }

    // ---- Helpers

    private <T> T in(Supplier<T> work) { return tx.execute(s -> work.get()); }
    private static Instant later(int hours) { return Instant.now().plus(hours, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS); }
    private EpisodeDistributionService.Item article(String body) {
        var view = in(() -> articles.change(PKG, new EpisodeDistributionService.Change(null, 0, "SAVE", "DEV", "ARTICLE", "Restarting is not recovery", body,
                "https://sre.google/sre-book/handling-overload/", "", "DEV", 0, null, true, false, false, false, false, null, null)));
        return view.items().getLast();
    }
    private void checksPassed() {
        for (String key : List.of("QA_EDITORIAL", "QA_RIGHTS"))
            sql.update("insert into episode_publishing_revision(package_id,field_key,revision,state,master_sha256) values(?,?,1,'PASS',?)", PKG, key, MASTER);
    }
    private PublishingCalendarService.Schedule dev(EpisodeDistributionService.Item item, Instant at) {
        return new PublishingCalendarService.Schedule("DEV_ARTICLE", PKG, item.id(), item.revision(), at, List.of("#Architecture", "backend"), null, null, true);
    }
    private EpisodeDistributionService.Item scheduledArticle() {
        checksPassed();
        var item = article(BODY);
        in(() -> calendar.schedule(dev(item, later(5)), UUID.randomUUID()));
        return item;
    }
    private PublishingCalendarService.View connectAndSchedule() throws Exception {
        connect();
        return in(() -> calendar.schedule(new PublishingCalendarService.Schedule("YOUTUBE_SHORT", PKG, REEL, shortRevision(), later(5), null, true, null, true), UUID.randomUUID()));
    }
    private int shortRevision() { return calendar.view().ready().stream().filter(r -> r.sourceId().equals(REEL)).findFirst().orElseThrow().revision(); }
    private void describeShort() {
        sql.update("""
                insert into episode_short_publishing_revision(reel_id,vertical_sha256,revision,title,description,hashtags,priority,launch_day,approved,audit_id,actor)
                values(?,?,1,'Why primes protect you','One short idea.','#Primes #Security',null,null,false,?,'test')""", REEL, VERTICAL, UUID.randomUUID());
    }
    private String connect() throws Exception {
        String consent = in(() -> calendar.connectYouTube());
        String state = consent.replaceAll(".*[?&]state=([^&]+).*", "$1");
        calendar.finishYouTube(state, "code");
        return state;
    }
    /** Moves the clock: the post is due now, as if the chosen time had come. */
    private void due() { sql.update("update scheduled_post set publish_at=now()-interval '2 minutes',next_attempt_at=now()-interval '1 second' where state in ('SCHEDULED','UPLOADED')"); }
    private void leaseOver() { sql.update("update scheduled_post set lease_until=now()-interval '1 second' where state='SENDING'"); }
    private PublishingCalendarService.Post only() { var posts = calendar.view().posts(); assertEquals(1, posts.size()); return posts.getFirst(); }
    private static void refused(String message, org.junit.jupiter.api.function.Executable work) {
        var e = assertThrows(ResponseStatusException.class, work);
        assertTrue(String.valueOf(e.getReason()).contains(message), e.getReason());
    }

    // ---- DEV

    @Test void anApprovedArticleGoesOutOnceAtItsTimeAndIsRecorded() {
        var item = article(BODY);
        refused("accuracy and rights checks", () -> in(() -> calendar.schedule(dev(item, later(5)), UUID.randomUUID())));
        checksPassed();
        refused("at least five minutes", () -> in(() -> calendar.schedule(dev(item, Instant.now()), UUID.randomUUID())));
        var ready = calendar.view().ready().stream().filter(r -> r.sourceId().equals(item.id())).findFirst().orElseThrow();
        assertNull(ready.problem());
        assertEquals("What a restart does not fix.", ready.payload().description());
        in(() -> calendar.schedule(dev(item, later(5)), UUID.randomUUID()));
        assertTrue(calendar.view().ready().stream().noneMatch(r -> r.sourceId().equals(item.id())));
        refused("already in the calendar", () -> in(() -> calendar.schedule(new PublishingCalendarService.Schedule("DEV_ARTICLE", PKG, item.id(), 3, later(6), List.of("backend"), null, null, true), UUID.randomUUID())));

        runner.tick();
        assertEquals(0, devPosts.size(), "nothing goes out early");
        due();
        runner.tick(); runner.tick();
        assertEquals(1, devPosts.size());
        var sent = devPosts.getFirst();
        assertEquals("Restarting is not recovery", sent.path("title").asText());
        assertEquals(ready.payload().body(), sent.path("body_markdown").asText(), "what was read is what was sent");
        assertFalse(sent.path("body_markdown").asText().contains("Subtitle:"));
        assertTrue(sent.path("published").asBoolean());
        assertEquals("[\"architecture\",\"backend\"]", sent.path("tags").toString());
        assertEquals("PUBLISHED", only().state());
        assertEquals("https://dev.to/director/restarting-1", only().url());
        var recorded = articles.get(PKG).items().stream().filter(i -> i.id().equals(item.id())).findFirst().orElseThrow();
        assertEquals("PUBLISHED", recorded.state());
        assertEquals("https://dev.to/director/restarting-1", recorded.publishedUrl());
        assertThrows(Exception.class, () -> sql.update("update scheduled_post set state='SCHEDULED'"), "a published post is final");
        assertThrows(Exception.class, () -> sql.update("delete from scheduled_post"));
        assertEquals(List.of("SCHEDULED", "SENDING", "PUBLISHED"), sql.queryForList("select state from scheduled_post_event where state<>'SCHEDULED' or id=(select min(id) from scheduled_post_event) order by id", String.class));
    }

    @Test void anUnclearAnswerIsNeverSentTwice() {
        scheduledArticle();
        devMode = "lost";
        due();
        runner.tick(); runner.tick(); leaseOver(); runner.tick();
        assertEquals(1, devPosts.size());
        assertEquals("CHECK", only().state());
        refused("address of the published post", () -> in(() -> calendar.resolve(only().id(), new PublishingCalendarService.Resolve("LIVE", "https://example.com/x"))));
        in(() -> calendar.resolve(only().id(), new PublishingCalendarService.Resolve("NOT_PUBLISHED", null)));
        assertTrue(only().movable());
        devMode = "ok";
        in(() -> calendar.move(only().id(), new PublishingCalendarService.Move(later(3))));
        due();
        runner.tick();
        assertEquals("PUBLISHED", only().state());
    }

    @Test void aLostAnswerIsLookedUpBeforeAskingTheDirector() {
        scheduledArticle();
        devMode = "lost-but-live";
        due();
        runner.tick();
        assertEquals("PUBLISHED", only().state());
        assertEquals(1, devPosts.size());
    }

    @Test void aRestartInTheMiddleNeverSendsAgain() {
        scheduledArticle();
        due();
        sql.update("update scheduled_post set state='SENDING',attempts=1,lease_until=now()-interval '1 second'");
        runner.tick();
        assertEquals(0, devPosts.size());
        assertEquals("CHECK", only().state());
    }

    @Test void temporaryAndFinalRefusalsAreDifferent() {
        scheduledArticle();
        devMode = "busy";
        due();
        runner.tick();
        assertEquals("SCHEDULED", only().state());
        assertTrue(only().issue().contains("Trying again"));
        runner.tick();
        assertEquals(1, devPosts.size(), "waits before the next attempt");
        devMode = "refused";
        due();
        runner.tick();
        assertEquals("FAILED", only().state());
        assertTrue(only().issue().contains("Tag is banned"));
    }

    @Test void changedPausedLateAndRemovedPostsStayHome() {
        var item = scheduledArticle();
        in(() -> calendar.pause(new PublishingCalendarService.Pause(true)));
        due();
        runner.tick();
        assertEquals("SCHEDULED", only().state());
        in(() -> calendar.pause(new PublishingCalendarService.Pause(false)));
        sql.update("update scheduled_post set publish_at=now()-interval '4 hours',next_attempt_at=now()-interval '4 hours'");
        runner.tick();
        assertEquals("FAILED", only().state());
        in(() -> calendar.move(only().id(), new PublishingCalendarService.Move(later(2))));
        in(() -> articles.change(PKG, new EpisodeDistributionService.Change(item.id(), 3, "SAVE", "DEV", "ARTICLE", "Restarting is not recovery", BODY + " More.",
                "", "", "DEV", 0, null, true, false, false, false, false, null, null)));
        due();
        runner.tick();
        assertEquals("FAILED", only().state());
        assertTrue(only().issue().contains("changed after you approved"));
        in(() -> calendar.cancel(only().id()));
        assertEquals(0, calendar.view().posts().size());
        assertEquals(0, devPosts.size());
    }

    @Test void devRulesAreCheckedBeforeScheduling() {
        checksPassed();
        var plain = article(BODY.replace("with AI assistance ", ""));
        refused("note when AI helped", () -> in(() -> calendar.schedule(dev(plain, later(5)), UUID.randomUUID())));
        refused("one to four DEV tags", () -> in(() -> calendar.schedule(new PublishingCalendarService.Schedule("DEV_ARTICLE", PKG, plain.id(), 1, later(5), List.of("a b"), null, true, true), UUID.randomUUID())));
        refused("text changed", () -> in(() -> calendar.schedule(new PublishingCalendarService.Schedule("DEV_ARTICLE", PKG, plain.id(), 2, later(5), List.of("backend"), null, true, true), UUID.randomUUID())));
        devMode = "bad-key";
        refused("did not accept the API key", () -> in(() -> calendar.schedule(new PublishingCalendarService.Schedule("DEV_ARTICLE", PKG, plain.id(), 1, later(5), List.of("backend"), null, true, true), UUID.randomUUID())));
        assertEquals("DRAFT", articles.get(PKG).items().getLast().state());
    }

    // ---- YouTube

    @Test void aShortIsUploadedPrivateAndOpensAtItsTime() throws Exception {
        assertEquals("Write a description and hashtags in Reels first.", calendar.view().ready().getFirst().problem());
        describeShort();
        refused("Connect YouTube first", () -> in(() -> calendar.schedule(new PublishingCalendarService.Schedule("YOUTUBE_SHORT", PKG, REEL, 1, later(5), null, null, null, true), UUID.randomUUID())));
        String state = connect();
        assertThrows(PublishingException.class, () -> calendar.finishYouTube(state, "code"), "one use only");
        assertEquals("Architectural Thinking", calendar.view().youtube().channel());
        assertFalse(sql.queryForObject("select token_cipher from publishing_connection", String.class).contains("refresh-secret"));
        in(() -> calendar.schedule(new PublishingCalendarService.Schedule("YOUTUBE_SHORT", PKG, REEL, 1, later(5), null, true, null, true), UUID.randomUUID()));
        assertEquals(1, sql.queryForObject("select count(*) from episode_short_publishing_revision where revision=2 and approved", Integer.class));
        Instant at = only().publishAt();
        runner.tick();
        assertEquals(0, opened.size(), "not before the last hour");
        sql.update("update scheduled_post set next_attempt_at=now()");
        runner.tick();
        assertEquals("UPLOADED", only().state());
        var video = opened.getFirst();
        assertEquals("private", video.path("status").path("privacyStatus").asText());
        assertEquals(at, Instant.parse(video.path("status").path("publishAt").asText()));
        assertTrue(video.path("status").path("containsSyntheticMedia").asBoolean());
        assertEquals("One short idea.\n\n#Primes #Security", video.path("snippet").path("description").asText());
        refused("already being sent", () -> in(() -> calendar.cancel(only().id())));
        due();
        runner.tick();
        assertEquals("UPLOADED", only().state(), "YouTube has not opened it yet");
        privacy = "public";
        sql.update("update scheduled_post set next_attempt_at=now()-interval '1 second'");
        runner.tick();
        assertEquals("PUBLISHED", only().state());
        assertEquals("https://www.youtube.com/shorts/vid12345678", only().url());
        assertEquals(1, opened.size());
        calendar.disconnectYouTube();
        assertNull(calendar.view().youtube().channel());
        assertTrue(calls.contains("POST /revoke"));
    }

    @Test void aCutUploadContinuesFromTheSameByte() throws Exception {
        describeShort();
        connectAndSchedule();
        putMode = "cut";
        sql.update("update scheduled_post set next_attempt_at=now()");
        runner.tick();
        assertEquals("UPLOADED", only().state());
        assertEquals(1, opened.size());
        assertEquals(MP4.length, stored);
    }

    @Test void anUploadWithALostAnswerIsFoundAgainAndNotRepeated() throws Exception {
        describeShort();
        connectAndSchedule();
        putMode = "done-but-silent";
        sql.update("update scheduled_post set next_attempt_at=now()");
        runner.tick();
        assertEquals("SENDING", only().state());
        putMode = "ok";
        refreshDead = true; // Even a revoked sign-in must not hide a video that is already there.
        leaseOver();
        runner.tick();
        assertEquals("UPLOADED", only().state());
        assertEquals(1, opened.size());
    }

    @Test void anUploadThatNeverConfirmsIsLeftToTheDirector() throws Exception {
        describeShort();
        connectAndSchedule();
        putMode = "down";
        sql.update("update scheduled_post set next_attempt_at=now()");
        runner.tick();
        for (int i = 0; i < 6; i++) { leaseOver(); runner.tick(); }
        assertEquals("CHECK", only().state());
        assertFalse(only().movable());
        assertEquals(1, opened.size());
    }

    @Test void aRevokedSignInAsksForANewConnection() throws Exception {
        describeShort();
        connectAndSchedule();
        refreshDead = true;
        sql.update("update scheduled_post set next_attempt_at=now()");
        runner.tick();
        assertEquals("FAILED", only().state());
        assertTrue(only().movable());
        assertNotNull(calendar.view().youtube().issue());
        assertEquals(0, opened.size());
    }

    // ---- Ownership

    @Test void anotherDirectorSeesAndChangesNothing() throws Exception {
        scheduledArticle();
        UUID post = only().id();
        String consent = in(() -> calendar.connectYouTube()), state = consent.replaceAll(".*[?&]state=([^&]+).*", "$1");
        signIn("other");
        assertEquals(0, calendar.view().posts().size());
        assertEquals(0, calendar.view().ready().size());
        refused("no longer be moved", () -> in(() -> calendar.move(post, new PublishingCalendarService.Move(later(2)))));
        refused("cannot be removed", () -> in(() -> calendar.cancel(post)));
        assertThrows(PublishingException.class, () -> calendar.finishYouTube(state, "code"));
        SecurityContextHolder.clearContext();
        assertThrows(ResponseStatusException.class, () -> calendar.view());
    }
}
