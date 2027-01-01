package com.architecturalthinking.mediaos.publishing;

import com.architecturalthinking.mediaos.publishing.PublishingCalendarService.Payload;
import com.architecturalthinking.mediaos.publishing.PublishingException.Kind;
import com.architecturalthinking.mediaos.workflow.EpisodeDistributionService;
import com.architecturalthinking.mediaos.workflow.EpisodeReelService;
import com.architecturalthinking.mediaos.workflow.MediaObjectStore;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Sends approved posts at their time, one at a time. The claim is saved before any call to a platform, so a crash can
 * never cause a second send: an interrupted post is first looked up, and when its result is unknown the Director decides.
 */
@Component
class PublishingRunner {
    private static final Logger LOG = LoggerFactory.getLogger(PublishingRunner.class);
    /** Older than this and the moment has passed: ask for a new time instead of publishing at a random hour. */
    private static final Duration LATE = Duration.ofHours(3);
    private static final int MAX_ATTEMPTS = 6;

    record Job(UUID id, UUID pkg, String issuer, String subject, String platform, UUID source, int revision, Payload payload,
               Instant publishAt, int attempts, String session) {}

    private final JdbcClient jdbc;
    private final PublishingCalendarService calendar;
    private final EpisodeReelService reels;
    private final EpisodeDistributionService articles;
    private final MediaObjectStore store;
    private final DevClient dev;
    private final YouTubeClient youtube;
    private final PublishingCrypto crypto;

    PublishingRunner(JdbcClient jdbc, PublishingCalendarService calendar, EpisodeReelService reels, EpisodeDistributionService articles,
                     MediaObjectStore store, DevClient dev, YouTubeClient youtube, PublishingCrypto crypto) {
        this.jdbc = jdbc; this.calendar = calendar; this.reels = reels; this.articles = articles;
        this.store = store; this.dev = dev; this.youtube = youtube; this.crypto = crypto;
    }

    // Its own thread: the shared scheduler can be busy for minutes with a film, and posts have an exact time.
    private final ScheduledExecutorService clock = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "publishing-calendar");
        thread.setDaemon(true);
        return thread;
    });
    @EventListener(ApplicationReadyEvent.class)
    void start() { clock.scheduleWithFixedDelay(this::tick, 20, 10, TimeUnit.SECONDS); }
    @PreDestroy
    void stop() { clock.shutdownNow(); }

    void tick() {
        try { recover(); send(); confirm(); }
        catch (RuntimeException e) { LOG.error("Publishing calendar tick failed", e); }
    }

    private Job claim(String where, String lease) {
        return jdbc.sql("""
                update scheduled_post set state='SENDING',attempts=attempts+1,lease_until=now()+cast(:lease as interval),updated_at=now()
                where id=(select s.id from scheduled_post s where """ + " " + where + """
                  order by s.publish_at limit 1 for update skip locked)
                returning *
                """).param("lease", lease).query((rs, i) -> new Job(rs.getObject("id", UUID.class), rs.getObject("package_id", UUID.class),
                rs.getString("director_issuer"), rs.getString("director_subject"), rs.getString("platform"), rs.getObject("source_id", UUID.class),
                rs.getInt("source_revision"), calendar.payload(rs.getString("payload")), rs.getObject("publish_at", OffsetDateTime.class).toInstant(),
                rs.getInt("attempts"), rs.getString("upload_session"))).optional().orElse(null);
    }

    /** A new, approved post whose time has come. */
    void send() {
        Job job = claim("""
                s.state='SCHEDULED' and s.next_attempt_at<=now() and not exists(select 1 from publishing_pause p
                  where p.director_issuer=s.director_issuer and p.director_subject=s.director_subject)
                """, "30 minutes");
        if (job == null) return;
        if (Instant.now().isAfter(job.publishAt().plus(LATE))) {
            fail(job, "Its time passed before it could be sent. Nothing was published. Choose a new time.");
            return;
        }
        run(job, false);
    }

    /** A post whose sending was cut off, for example by a restart. */
    void recover() {
        Job job = claim("s.state='SENDING' and s.lease_until<now()", "30 minutes");
        if (job != null) run(job, true);
    }

    private void run(Job job, boolean interrupted) {
        try {
            if (PublishingCalendarService.SHORT.equals(job.platform())) sendShort(job);
            else sendArticle(job, interrupted);
        } catch (PublishingException e) {
            // Once something may have reached the platform, only a lookup or the Director can close the post.
            boolean sent = uploadOpen(job) || interrupted && PublishingCalendarService.ARTICLE.equals(job.platform());
            if (e.kind == Kind.REJECTED && YouTubeClient.RECONNECT.equals(e.getMessage())) disconnected(job);
            if (e.kind == Kind.RETRY && job.attempts() < MAX_ATTEMPTS) retry(job, e.getMessage(), sent);
            else if (e.kind == Kind.UNKNOWN || sent) check(job, e.getMessage(), null, null);
            else fail(job, e.getMessage() + " Nothing was published.");
        } catch (Exception e) {
            LOG.error("Scheduled post {} needs a check", job.id(), e);
            check(job, "MediaOS could not confirm what happened.", null, null);
        }
    }

    private boolean uploadOpen(Job job) {
        return jdbc.sql("select upload_session is not null from scheduled_post where id=:id").param("id", job.id()).query(Boolean.class).single();
    }

    // ---- DEV

    private void sendArticle(Job job, boolean interrupted) throws PublishingException {
        String title = job.payload().title();
        var existing = dev.findByTitle(title);
        if (existing.isPresent() && existing.get().published()) {
            // After an interruption this is our own article. Otherwise somebody published the same title earlier.
            if (interrupted) published(job, existing.get().id(), existing.get().url());
            else check(job, "An article with this title is already on DEV.", existing.get().id(), existing.get().url());
            return;
        }
        if (interrupted) throw new PublishingException(Kind.UNKNOWN, "Sending was interrupted and the article is not on DEV yet.");
        if (!articles.stillReady(job.pkg(), job.source(), job.revision())) {
            fail(job, "The article changed after you approved it. Remove this post and schedule the new text.");
            return;
        }
        var p = job.payload();
        DevClient.Article article;
        try { article = dev.publish(title, p.body(), p.description(), p.tags()); }
        catch (PublishingException e) {
            if (e.kind != Kind.UNKNOWN) throw e;
            DevClient.Article found = null;
            try { found = dev.findByTitle(title).filter(DevClient.Article::published).orElse(null); }
            catch (PublishingException ignored) { /* the first answer decides */ }
            if (found == null) throw e;
            article = found;
        }
        published(job, article.id(), article.url());
    }

    // ---- YouTube

    private void sendShort(Job job) throws Exception {
        String session = job.session() == null ? null : crypto.decrypt(job.session());
        long received = 0;
        if (session != null) {
            var progress = youtube.query(session);
            if (progress.videoId() != null) { uploaded(job, progress.videoId()); return; }
            received = progress.received();
        }
        var media = reels.approvedShort(job.pkg(), job.source(), job.revision(), job.payload().sha256()).orElse(null);
        if (media == null) {
            if (session != null) throw new PublishingException(Kind.UNKNOWN, "The Short changed while it was being uploaded.");
            fail(job, "The Short or its text changed after you approved it. Remove this post and schedule the new version.");
            return;
        }
        Path file = Files.createTempFile("mediaos-short-", ".mp4");
        try {
            try (var out = Files.newOutputStream(file)) { store.streamVideoRange(media.key(), media.sha(), media.bytes(), 0, media.bytes() - 1, out); }
            catch (Exception e) {
                LOG.warn("Short {} could not be read from storage", job.id(), e);
                throw new PublishingException(Kind.RETRY, "The video could not be read from storage.");
            }
            if (Files.size(file) != media.bytes() || !MediaObjectStore.sha256(file).equals(media.sha()))
                throw new PublishingException(Kind.REJECTED, "The stored Short does not match the one you locked.");
            if (session == null) {
                var p = job.payload();
                session = youtube.open(access(job), new YouTubeClient.Upload(p.title(), p.description(), p.tags(), p.synthetic(), job.publishAt()), media.bytes());
                // Saved before the first byte, so an interrupted upload continues instead of starting again.
                jdbc.sql("update scheduled_post set upload_session=:session,updated_at=now() where id=:id and state='SENDING'")
                        .param("session", crypto.encrypt(session)).param("id", job.id()).update();
            }
            upload(job, session, file, received);
        } finally { Files.deleteIfExists(file); }
    }

    private void upload(Job job, String session, Path file, long received) throws Exception {
        PublishingException last = null;
        for (int part = 0; part < 4; part++) {
            try {
                var progress = part == 0 ? youtube.upload(session, file, received) : youtube.query(session);
                if (progress.videoId() == null && part > 0) progress = youtube.upload(session, file, progress.received());
                if (progress.videoId() != null) { uploaded(job, progress.videoId()); return; }
            } catch (PublishingException e) {
                if (e.kind == Kind.UNKNOWN) throw e;
                last = e;
            }
        }
        // YouTube keeps the open upload. Ask it again in a few minutes before deciding anything.
        if (job.attempts() >= MAX_ATTEMPTS) throw new PublishingException(Kind.UNKNOWN, "The upload to YouTube could not be confirmed.");
        LOG.warn("Short upload {} paused: {}", job.id(), last == null ? "incomplete" : last.getMessage());
        jdbc.sql("update scheduled_post set lease_until=now()+interval '3 minutes',updated_at=now() where id=:id and state='SENDING'").param("id", job.id()).update();
    }

    private String access(Job job) throws PublishingException {
        String cipher = jdbc.sql("select token_cipher from publishing_connection where director_issuer=:issuer and director_subject=:subject")
                .param("issuer", job.issuer()).param("subject", job.subject()).query(String.class).optional()
                .orElseThrow(() -> new PublishingException(Kind.REJECTED, YouTubeClient.RECONNECT));
        return youtube.refresh(crypto.decrypt(cipher));
    }

    /** YouTube makes the Short public by itself. This only checks that it happened. */
    void confirm() {
        record Waiting(Job job, String videoId) {}
        var waiting = jdbc.sql("""
                update scheduled_post set next_attempt_at=now()+interval '5 minutes' where id=(select id from scheduled_post
                  where state='UPLOADED' and publish_at<now()-interval '1 minute' and next_attempt_at<=now() order by next_attempt_at limit 1 for update skip locked)
                returning *
                """).query((rs, i) -> new Waiting(new Job(rs.getObject("id", UUID.class), rs.getObject("package_id", UUID.class),
                rs.getString("director_issuer"), rs.getString("director_subject"), rs.getString("platform"), rs.getObject("source_id", UUID.class),
                rs.getInt("source_revision"), null, rs.getObject("publish_at", OffsetDateTime.class).toInstant(), 0, null), rs.getString("external_id")))
                .optional().orElse(null);
        if (waiting == null) return;
        Job job = waiting.job();
        boolean late = Instant.now().isAfter(job.publishAt().plus(Duration.ofMinutes(30)));
        try {
            var status = youtube.status(access(job), waiting.videoId());
            if (status == null) check(job, "The video is no longer on YouTube.", null, null);
            else if ("rejected".equals(status.upload()) || "failed".equals(status.upload()))
                check(job, "YouTube did not accept the video" + (status.reason().isBlank() ? "." : ": " + status.reason() + "."), null, null);
            else if ("public".equals(status.privacy())) published(job, waiting.videoId(), shortUrl(waiting.videoId()));
            else if (late) check(job, "YouTube still shows the video as " + status.privacy() + ".", null, null);
        } catch (PublishingException e) {
            if (YouTubeClient.RECONNECT.equals(e.getMessage())) disconnected(job);
            if (late) check(job, "MediaOS could not see whether YouTube published it. " + e.getMessage(), null, null);
        } catch (RuntimeException e) {
            LOG.error("Short {} could not be confirmed", job.id(), e);
        }
    }

    private static String shortUrl(String id) { return "https://www.youtube.com/shorts/" + id; }

    // ---- Results

    private void uploaded(Job job, String videoId) {
        jdbc.sql("""
                update scheduled_post set state='UPLOADED',lease_until=null,upload_session=null,external_id=:video,external_url=:url,issue=null,
                  next_attempt_at=publish_at+interval '1 minute',updated_at=now() where id=:id and state='SENDING'
                """).param("video", videoId).param("url", shortUrl(videoId)).param("id", job.id()).update();
        LOG.info("SCHEDULED_SHORT_UPLOADED id={} video={} publishAt={}", job.id(), videoId, job.publishAt());
    }

    private void published(Job job, String externalId, String url) {
        int changed = jdbc.sql("""
                update scheduled_post set state='PUBLISHED',lease_until=null,external_id=:external,external_url=:url,issue=null,updated_at=now()
                where id=:id and state in ('SENDING','UPLOADED')
                """).param("external", externalId).param("url", url).param("id", job.id()).update();
        LOG.info("SCHEDULED_POST_PUBLISHED id={} platform={}", job.id(), job.platform());
        if (changed == 1 && PublishingCalendarService.ARTICLE.equals(job.platform()))
            try { articles.recordScheduled(job.pkg(), job.source(), job.revision(), url, LocalDate.now(ZoneOffset.UTC)); }
            catch (RuntimeException e) { LOG.error("Article {} is live but Distribution was not updated", job.id(), e); }
    }

    private void retry(Job job, String reason, boolean sent) {
        // A post that may have been sent stays claimed and is looked up again. Everything else waits for its next turn.
        jdbc.sql("""
                update scheduled_post set state=case when :sent then 'SENDING' else 'SCHEDULED' end,
                  lease_until=case when :sent then now()+interval '3 minutes' end,
                  next_attempt_at=now()+make_interval(mins=>least(30,(1<<attempts))),issue=:issue,updated_at=now()
                where id=:id and state='SENDING'
                """).param("sent", sent).param("issue", reason + " Trying again.").param("id", job.id()).update();
    }

    private void fail(Job job, String reason) {
        LOG.warn("SCHEDULED_POST_FAILED id={} reason={}", job.id(), reason);
        jdbc.sql("update scheduled_post set state='FAILED',lease_until=null,issue=:issue,updated_at=now() where id=:id and state='SENDING'")
                .param("issue", reason).param("id", job.id()).update();
    }

    private void check(Job job, String reason, String externalId, String url) {
        LOG.warn("SCHEDULED_POST_CHECK id={} reason={}", job.id(), reason);
        jdbc.sql("""
                update scheduled_post set state='CHECK',lease_until=null,issue=:issue,external_id=coalesce(:external,external_id),
                  external_url=coalesce(:url,external_url),updated_at=now() where id=:id and state in ('SENDING','UPLOADED')
                """).param("issue", reason).param("external", externalId, java.sql.Types.VARCHAR).param("url", url, java.sql.Types.VARCHAR)
                .param("id", job.id()).update();
    }

    private void disconnected(Job job) {
        jdbc.sql("update publishing_connection set issue=:issue where director_issuer=:issuer and director_subject=:subject")
                .param("issue", YouTubeClient.RECONNECT).param("issuer", job.issuer()).param("subject", job.subject()).update();
    }
}
