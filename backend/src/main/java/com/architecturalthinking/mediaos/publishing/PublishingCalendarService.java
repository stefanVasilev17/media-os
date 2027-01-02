package com.architecturalthinking.mediaos.publishing;

import com.architecturalthinking.mediaos.publishing.PublishingException.Kind;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.system.RetiredEpisodes;
import com.architecturalthinking.mediaos.workflow.EpisodeDistributionService;
import com.architecturalthinking.mediaos.workflow.EpisodeReelService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/** Everything the Director does in the calendar. Sending happens only in PublishingRunner. */
@Service
public class PublishingCalendarService {
    static final String SHORT = "YOUTUBE_SHORT", ARTICLE = "DEV_ARTICLE";
    /** Shorts go up early as private, so YouTube has processed them by their time. */
    static final Duration UPLOAD_LEAD = Duration.ofMinutes(60);
    private static final Pattern LEAD_LINE = Pattern.compile("(?im)\\A((?:.*\\R){0,6}?)(?:Subtitle|Description):[ \\t]*(\\S.*?)[ \\t]*(?:\\R|\\z)");
    private static final Pattern AI_NOTE = Pattern.compile("(?i)\\bAI[- ](?:assist|generat)|\\b(?:assistance|help) (?:of|from) (?:an )?AI\\b");

    /** What is sent, word for word. sha256 is set for Shorts only. */
    public record Payload(String title, String description, String body, List<String> tags, String sha256, boolean synthetic) {}
    public record Post(UUID id, UUID packageId, String episodeKey, String platform, UUID sourceId, Payload payload, String videoUrl,
                       Instant publishAt, String state, String url, String issue, boolean movable) {}
    public record Ready(String platform, UUID packageId, String episodeKey, UUID sourceId, int revision, Payload payload,
                        String videoUrl, boolean aiNoteMissing, String problem, String fixView) {}
    public record YouTube(boolean configured, String channel, String issue) {}
    public record View(boolean paused, YouTube youtube, boolean devConfigured, List<Post> posts, List<Ready> ready) {}
    public record Schedule(String platform, UUID packageId, UUID sourceId, Integer expectedRevision, Instant publishAt, List<String> tags,
                           Boolean synthetic, Boolean writtenWithoutAi, Boolean confirm) {}
    public record Move(Instant publishAt) {}
    public record Resolve(String outcome, String url) {}
    public record Pause(Boolean paused) {}

    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final EpisodeReelService reels;
    private final EpisodeDistributionService articles;
    private final DevClient dev;
    private final YouTubeClient youtube;
    private final PublishingCrypto crypto;

    public PublishingCalendarService(JdbcClient jdbc, ObjectMapper mapper, EpisodeReelService reels, EpisodeDistributionService articles,
                                     DevClient dev, YouTubeClient youtube, PublishingCrypto crypto) {
        this.jdbc = jdbc; this.mapper = mapper; this.reels = reels; this.articles = articles;
        this.dev = dev; this.youtube = youtube; this.crypto = crypto;
    }

    private static ResponseStatusException bad(String reason) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason); }
    private static ResponseStatusException conflict(String reason) { return new ResponseStatusException(HttpStatus.CONFLICT, reason); }

    @Transactional(readOnly = true)
    public View view() {
        var actor = DirectorIdentity.requireDirector();
        List<Post> posts = posts(actor);
        var taken = posts.stream().filter(p -> !"FAILED".equals(p.state())).map(Post::sourceId).toList();
        record Episode(UUID id, String key) {}
        var episodes = jdbc.sql("select id,episode_key from episode_package_import where director_issuer=:issuer and director_subject=:subject and episode_key not in "
                        + RetiredEpisodes.SQL_LIST + " order by imported_at desc")
                .param("issuer", actor.issuer()).param("subject", actor.subject())
                .query((rs, i) -> new Episode(rs.getObject(1, UUID.class), rs.getString(2))).list();
        List<Ready> ready = new ArrayList<>();
        for (Episode episode : episodes) {
            reels.shorts(episode.id()).items().stream().filter(s -> !taken.contains(s.reelId())).map(s -> ready(episode.id(), episode.key(), s)).forEach(ready::add);
            var editorial = articles.get(episode.id());
            editorial.items().stream().filter(i -> "DEV".equals(i.platform()) && !List.of("PUBLISHED", "SKIPPED", "BLOCKED").contains(i.state()))
                    .filter(i -> !taken.contains(i.id())).map(i -> ready(episode.id(), episode.key(), i, editorial)).forEach(ready::add);
        }
        ready.sort(Comparator.comparing(r -> r.problem() != null));
        boolean paused = jdbc.sql("select exists(select 1 from publishing_pause where director_issuer=:issuer and director_subject=:subject)")
                .param("issuer", actor.issuer()).param("subject", actor.subject()).query(Boolean.class).single();
        YouTube channel = jdbc.sql("select channel_title,issue from publishing_connection where director_issuer=:issuer and director_subject=:subject")
                .param("issuer", actor.issuer()).param("subject", actor.subject())
                .query((rs, i) -> new YouTube(youtubeConfigured(), rs.getString(1), rs.getString(2))).optional()
                .orElse(new YouTube(youtubeConfigured(), null, null));
        return new View(paused, channel, dev.configured(), posts, ready);
    }

    private boolean youtubeConfigured() { return youtube.configured() && crypto.ready(); }

    private List<Post> posts(DirectorIdentity.Actor actor) {
        return jdbc.sql("""
                select s.*,p.episode_key from scheduled_post s join episode_package_import p on p.id=s.package_id
                where s.director_issuer=:issuer and s.director_subject=:subject and s.state<>'CANCELLED' order by s.publish_at,s.created_at
                """).param("issuer", actor.issuer()).param("subject", actor.subject()).query((rs, i) -> {
            UUID pkg = rs.getObject("package_id", UUID.class), source = rs.getObject("source_id", UUID.class);
            String platform = rs.getString("platform"), state = rs.getString("state");
            return new Post(rs.getObject("id", UUID.class), pkg, rs.getString("episode_key"), platform, source, payload(rs.getString("payload")),
                    SHORT.equals(platform) ? shortVideo(pkg, source) : null, rs.getObject("publish_at", OffsetDateTime.class).toInstant(), state,
                    rs.getString("external_url"), rs.getString("issue"),
                    "SCHEDULED".equals(state) || "FAILED".equals(state) && rs.getString("external_id") == null);
        }).list();
    }

    Payload payload(String json) {
        try { return mapper.readValue(json, Payload.class); }
        catch (JsonProcessingException e) { throw new IllegalStateException("Stored post is unreadable.", e); }
    }

    private static String shortVideo(UUID pkg, UUID reel) {
        return "/api/v1/episode-packages/" + pkg + "/reels/" + reel + "/vertical/video?version=AT_VERTICAL_V2";
    }

    static Ready ready(UUID pkg, String key, EpisodeReelService.ShortPublication s) {
        var m = s.metadata();
        String description = (m.description().strip() + "\n\n" + m.hashtags().strip()).strip();
        List<String> tags = m.hashtags().isBlank() ? List.of() : Arrays.stream(m.hashtags().strip().split("\\s+")).map(t -> t.replaceFirst("^#", "")).toList();
        var payload = new Payload(m.title(), description, "", tags, s.verticalSha256(), false);
        String problem = m.description().isBlank() || m.hashtags().isBlank() ? "Write a description and hashtags in Reels first."
                : (m.title() + description).matches("(?s).*[<>].*") ? "YouTube does not accept < or > in the title and description."
                : description.getBytes(StandardCharsets.UTF_8).length > 5000 ? "The description is too long for YouTube." : null;
        return new Ready(SHORT, pkg, key, s.reelId(), m.revision(), payload, s.videoUrl(), false, problem, problem == null ? null : "reels");
    }

    static Ready ready(UUID pkg, String key, EpisodeDistributionService.Item item, EpisodeDistributionService.View editorial) {
        String body = item.body().strip(), description = "";
        var lead = LEAD_LINE.matcher(body);
        if (lead.find()) { description = lead.group(2); body = (lead.group(1) + body.substring(lead.end())).strip(); }
        if (!item.sources().isBlank()) body += "\n\n## References\n\n" + item.sources().strip();
        String lower = body.toLowerCase(Locale.ROOT);
        String problem = EpisodeDistributionService.reviewProblem(item, editorial.editorialQa(), editorial.masterSha256());
        // DEV reads a leading --- block as settings that could override the approved title.
        if (problem == null && body.startsWith("---")) problem = "The article cannot start with ---.";
        if (problem == null && item.title().length() > 128) problem = "DEV titles can have up to 128 characters.";
        if (problem == null && (lower.contains("youtube.com") || lower.contains("youtu.be"))) problem = "DEV does not allow promotional video links.";
        String fix = problem == null ? null : editorial.editorialQa() ? "distribution" : "publishing";
        return new Ready(ARTICLE, pkg, key, item.id(), item.revision(), new Payload(item.title(), description, body, List.of(), null, false),
                null, !AI_NOTE.matcher(body).find(), problem, fix);
    }

    static List<String> devTags(List<String> raw) {
        List<String> tags = raw == null ? List.of() : raw.stream().filter(Objects::nonNull).map(t -> t.strip().replaceFirst("^#", "").toLowerCase(Locale.ROOT))
                .filter(t -> !t.isEmpty()).distinct().toList();
        if (tags.isEmpty() || tags.size() > 4 || tags.stream().anyMatch(t -> !t.matches("[a-z0-9]{2,30}")))
            throw bad("Add one to four DEV tags with only letters and numbers.");
        return tags;
    }

    private static void requireTime(Instant at) {
        Instant now = Instant.now();
        if (at == null || at.isBefore(now.plus(Duration.ofMinutes(5))) || at.isAfter(now.plus(Duration.ofDays(365))))
            throw bad("Choose a time at least five minutes from now and within a year.");
    }

    private static Instant firstAttempt(String platform, Instant at) { return SHORT.equals(platform) ? at.minus(UPLOAD_LEAD) : at; }
    private static OffsetDateTime db(Instant at) { return at.atOffset(ZoneOffset.UTC); }

    /** Approves the exact text or clip on screen and puts it in the calendar. */
    @Transactional
    public View schedule(Schedule request, UUID audit) {
        var actor = DirectorIdentity.requireDirector();
        if (request == null || !Boolean.TRUE.equals(request.confirm()) || audit == null) throw conflict("Confirm that you checked this post.");
        if (request.packageId() == null || request.sourceId() == null || request.expectedRevision() == null) throw bad("Choose what to publish.");
        requireTime(request.publishAt());
        int revision;
        Payload payload;
        if (SHORT.equals(request.platform())) {
            if (!connected(actor)) throw conflict("Connect YouTube first.");
            var current = reels.shorts(request.packageId()).items().stream().filter(s -> s.reelId().equals(request.sourceId())).findFirst()
                    .orElseThrow(() -> conflict("This Short is no longer locked from the current Full Video."));
            Ready ready = ready(request.packageId(), "", current);
            requireReady(ready, request);
            var m = current.metadata();
            revision = m.revision();
            if (!m.approved()) {
                revision = reels.saveShort(request.packageId(), request.sourceId(), new EpisodeReelService.ShortChange(current.verticalSha256(), m.revision(),
                                m.title(), m.description(), m.hashtags(), m.priority() == null ? 1 : m.priority(), m.launchDay() == null ? 0 : m.launchDay(), true, true), audit)
                        .items().stream().filter(s -> s.reelId().equals(request.sourceId())).findFirst().orElseThrow().metadata().revision();
            }
            var p = ready.payload();
            payload = new Payload(p.title(), p.description(), "", p.tags(), p.sha256(), Boolean.TRUE.equals(request.synthetic()));
        } else if (ARTICLE.equals(request.platform())) {
            if (!dev.configured()) throw conflict("The DEV key is not set up yet.");
            var editorial = articles.get(request.packageId());
            var item = editorial.items().stream().filter(i -> i.id().equals(request.sourceId()) && "DEV".equals(i.platform())).findFirst()
                    .orElseThrow(() -> conflict("This article is not available."));
            Ready ready = ready(request.packageId(), "", item, editorial);
            requireReady(ready, request);
            if (ready.aiNoteMissing() && !Boolean.TRUE.equals(request.writtenWithoutAi()))
                throw conflict("DEV asks for a note when AI helped. Add it to the article, or confirm that you wrote it without AI.");
            var tags = devTags(request.tags());
            requireDevKey();
            String state = item.state();
            revision = item.revision();
            for (String action : "DRAFT".equals(state) ? List.of("APPROVE", "READY") : "APPROVED".equals(state) ? List.of("READY") : List.<String>of()) {
                int expected = revision;
                articles.change(request.packageId(), new EpisodeDistributionService.Change(item.id(), expected, action, null, null, null, null, null, null, null, null,
                        "Approved in the publishing calendar for DEV at " + request.publishAt() + ": full text read, facts, rights and DEV rules confirmed by the Director.",
                        true, true, true, true, Boolean.TRUE.equals(request.writtenWithoutAi()), null, null));
                revision = expected + 1;
            }
            var p = ready.payload();
            payload = new Payload(p.title(), p.description(), p.body(), tags, null, false);
        } else throw bad("Unknown platform.");
        try {
            jdbc.sql("""
                    insert into scheduled_post(id,package_id,director_issuer,director_subject,platform,source_id,source_revision,payload,publish_at,next_attempt_at,audit_id,actor)
                    values(:id,:pkg,:issuer,:subject,:platform,:source,:revision,cast(:payload as jsonb),:at,:next,:audit,:actor)
                    """).param("id", UUID.randomUUID()).param("pkg", request.packageId()).param("issuer", actor.issuer()).param("subject", actor.subject())
                    .param("platform", request.platform()).param("source", request.sourceId()).param("revision", revision)
                    .param("payload", mapper.writeValueAsString(payload)).param("at", db(request.publishAt()))
                    .param("next", db(firstAttempt(request.platform(), request.publishAt()))).param("audit", audit).param("actor", actor.auditName()).update();
        } catch (DuplicateKeyException e) { throw conflict("This is already in the calendar.");
        } catch (JsonProcessingException e) { throw new IllegalStateException(e); }
        return view();
    }

    private static void requireReady(Ready ready, Schedule request) {
        if (ready.revision() != request.expectedRevision()) throw conflict("The text changed. Open it again and read the new version.");
        if (ready.problem() != null) throw conflict(ready.problem());
    }

    private void requireDevKey() {
        try { dev.username(); }
        catch (PublishingException e) { throw conflict(e.getMessage()); }
    }

    private boolean connected(DirectorIdentity.Actor actor) {
        return youtubeConfigured() && jdbc.sql("select exists(select 1 from publishing_connection where director_issuer=:issuer and director_subject=:subject and issue is null)")
                .param("issuer", actor.issuer()).param("subject", actor.subject()).query(Boolean.class).single();
    }

    @Transactional
    public View move(UUID id, Move request) {
        var actor = DirectorIdentity.requireDirector();
        if (request == null) throw bad("Choose a time.");
        requireTime(request.publishAt());
        try {
            int changed = jdbc.sql("""
                    update scheduled_post set state='SCHEDULED',publish_at=:at,attempts=0,issue=null,upload_session=null,updated_at=now(),
                      next_attempt_at=cast(:at as timestamptz)-case when platform='YOUTUBE_SHORT' then interval '60 minutes' else interval '0' end
                    where id=:id and director_issuer=:issuer and director_subject=:subject
                      and (state='SCHEDULED' or (state='FAILED' and external_id is null))
                    """).param("id", id).param("at", db(request.publishAt())).param("issuer", actor.issuer()).param("subject", actor.subject()).update();
            if (changed != 1) throw conflict("This post can no longer be moved.");
        } catch (DuplicateKeyException e) { throw conflict("This is already in the calendar."); }
        return view();
    }

    @Transactional
    public View cancel(UUID id) {
        var actor = DirectorIdentity.requireDirector();
        int changed = jdbc.sql("""
                update scheduled_post set state='CANCELLED',updated_at=now() where id=:id and director_issuer=:issuer and director_subject=:subject
                  and state in ('SCHEDULED','FAILED')
                """).param("id", id).param("issuer", actor.issuer()).param("subject", actor.subject()).update();
        if (changed != 1) throw conflict("This post is already being sent, so it cannot be removed here.");
        return view();
    }

    /** Only the Director can say what happened to a post whose result MediaOS could not confirm. */
    @Transactional
    public View resolve(UUID id, Resolve request) {
        var actor = DirectorIdentity.requireDirector();
        record Unsure(UUID pkg, String platform, UUID source, int revision) {}
        var post = jdbc.sql("""
                select package_id,platform,source_id,source_revision from scheduled_post
                where id=:id and director_issuer=:issuer and director_subject=:subject and state='CHECK' for update
                """).param("id", id).param("issuer", actor.issuer()).param("subject", actor.subject())
                .query((rs, i) -> new Unsure(rs.getObject(1, UUID.class), rs.getString(2), rs.getObject(3, UUID.class), rs.getInt(4)))
                .optional().orElseThrow(() -> conflict("This post does not need a check."));
        if (request != null && "LIVE".equals(request.outcome())) {
            String url = request.url() == null ? "" : request.url().strip();
            boolean valid = ARTICLE.equals(post.platform()) ? url.matches("https://dev\\.to/[A-Za-z0-9_-]+/[A-Za-z0-9_-]+")
                    : url.matches("https://(www\\.)?youtube\\.com/(shorts/|watch\\?v=)[A-Za-z0-9_-]{11}([?&].*)?|https://youtu\\.be/[A-Za-z0-9_-]{11}(\\?.*)?");
            if (!valid) throw bad("Paste the address of the published post.");
            jdbc.sql("update scheduled_post set state='PUBLISHED',external_url=:url,issue=null,updated_at=now() where id=:id").param("url", url).param("id", id).update();
            if (ARTICLE.equals(post.platform())) articles.recordScheduled(post.pkg(), post.source(), post.revision(), url, java.time.LocalDate.now(ZoneOffset.UTC));
        } else if (request != null && "NOT_PUBLISHED".equals(request.outcome())) {
            jdbc.sql("update scheduled_post set state='FAILED',external_id=null,external_url=null,issue='You confirmed it was not published. Choose a new time.',updated_at=now() where id=:id")
                    .param("id", id).update();
        } else throw bad("Say whether the post is live.");
        return view();
    }

    @Transactional
    public View pause(Pause request) {
        var actor = DirectorIdentity.requireDirector();
        if (request == null || request.paused() == null) throw bad("Choose pause or resume.");
        jdbc.sql(request.paused()
                ? "insert into publishing_pause(director_issuer,director_subject) values(:issuer,:subject) on conflict do nothing"
                : "delete from publishing_pause where director_issuer=:issuer and director_subject=:subject")
                .param("issuer", actor.issuer()).param("subject", actor.subject()).update();
        return view();
    }

    /** The Google consent address. The state can be used once, by this Director, for ten minutes. */
    @Transactional
    public String connectYouTube() {
        var actor = DirectorIdentity.requireDirector();
        if (!youtubeConfigured()) throw conflict("YouTube is not set up on the server yet.");
        String state = secret(), verifier = secret();
        jdbc.sql("delete from publishing_oauth_state where expires_at<now() or (director_issuer=:issuer and director_subject=:subject)")
                .param("issuer", actor.issuer()).param("subject", actor.subject()).update();
        jdbc.sql("""
                insert into publishing_oauth_state(state_sha256,director_issuer,director_subject,verifier_cipher,expires_at)
                values(:state,:issuer,:subject,:verifier,now()+interval '10 minutes')
                """).param("state", HexFormat.of().formatHex(sha256(state))).param("issuer", actor.issuer()).param("subject", actor.subject())
                .param("verifier", crypto.encrypt(verifier)).update();
        return youtube.consentUrl(state, Base64.getUrlEncoder().withoutPadding().encodeToString(sha256(verifier)));
    }

    public void finishYouTube(String state, String code) throws PublishingException {
        var actor = DirectorIdentity.requireDirector();
        if (state == null || code == null || !youtubeConfigured()) throw new PublishingException(Kind.REJECTED, "Google did not finish the connection.");
        String verifier = jdbc.sql("""
                delete from publishing_oauth_state where state_sha256=:state and director_issuer=:issuer and director_subject=:subject and expires_at>now()
                returning verifier_cipher
                """).param("state", HexFormat.of().formatHex(sha256(state))).param("issuer", actor.issuer()).param("subject", actor.subject())
                .query(String.class).optional().orElseThrow(() -> new PublishingException(Kind.REJECTED, "This connection link expired. Try again."));
        var tokens = youtube.exchange(code, crypto.decrypt(verifier));
        var channel = youtube.channel(tokens.access());
        String title = channel.title().length() > 200 ? channel.title().substring(0, 200) : channel.title();
        jdbc.sql("""
                insert into publishing_connection(director_issuer,director_subject,channel_id,channel_title,token_cipher)
                values(:issuer,:subject,:id,:title,:token) on conflict(director_issuer,director_subject) do update
                set channel_id=excluded.channel_id,channel_title=excluded.channel_title,token_cipher=excluded.token_cipher,issue=null,connected_at=now()
                """).param("issuer", actor.issuer()).param("subject", actor.subject()).param("id", channel.id()).param("title", title)
                .param("token", crypto.encrypt(tokens.refresh())).update();
    }

    public View disconnectYouTube() {
        var actor = DirectorIdentity.requireDirector();
        jdbc.sql("delete from publishing_connection where director_issuer=:issuer and director_subject=:subject returning token_cipher")
                .param("issuer", actor.issuer()).param("subject", actor.subject()).query(String.class).optional().ifPresent(cipher -> {
                    // Our copy is already gone. Telling Google as well is best effort.
                    try { youtube.revoke(crypto.decrypt(cipher)); } catch (PublishingException | IllegalStateException ignored) { /* see above */ }
                });
        return view();
    }

    private static String secret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
    private static byte[] sha256(String value) {
        try { return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII)); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
