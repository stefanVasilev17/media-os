package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.system.RetiredEpisodes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Lists and permanently deletes the stored videos and voices of {@link RetiredEpisodes}. Database records stay.
 * A file is listed only while it exists in private storage, so an interrupted deletion can simply be repeated.
 */
@Service
public class RetiredMediaService {
    private static final Logger log = LoggerFactory.getLogger(RetiredMediaService.class);

    /** Every stored file with its owner. The same key may appear more than once, for example a film and its render. */
    private static final String MEDIA = """
            with media as (
              select r.input_props->>'packageId' package_id,coalesce(r.input_props->>'shotKey','') shot,'VIDEO' kind,
                     r.video_object_key object_key,r.video_sha256 sha256,r.video_object_bytes bytes,r.created_at
                from remotion_render r
              union all
              select s.package_id::text,s.shot_key,'VOICE',t.audio_object_key,t.audio_sha256,t.audio_size_bytes,t.generated_at
                from episode_package_voice_take t join episode_package_shot s on s.id=t.shot_id
              union all
              select s.package_id::text,s.shot_key,'VOICE',q.uploaded_object_key,q.uploaded_object_sha256,q.uploaded_object_bytes,q.started_at
                from episode_package_voice_request q join episode_package_shot s on s.id=q.shot_id
              union all
              select l.package_id::text,l.shot_key,'VIDEO',r.video_object_key,r.video_sha256,r.video_object_bytes,r.created_at
                from episode_director_shot_lock l join remotion_render r on r.id=l.render_id
              union all
              select package_id::text,'Full Video','VIDEO',object_key,sha256,byte_count,created_at from episode_director_film
              union all
              select package_id::text,'Full Video','VIDEO',object_key,sha256,byte_count,created_at from episode_director_first_pass_film
              union all
              select package_id::text,'Reel','VIDEO',object_key,sha256,byte_count,created_at from episode_reel
              union all
              select e.package_id::text,'Reel','VIDEO',v.object_key,v.sha256,v.byte_count,v.created_at
                from episode_reel_vertical v join episode_reel e on e.id=v.reel_id
            ), owned as (
              select m.*,p.episode_key,
                     coalesce(p.episode_key in %1$s and p.director_issuer=:issuer and p.director_subject=:subject,false) retired
                from media m left join episode_package_import p on p.id::text=m.package_id
               where m.object_key is not null
            )
            select object_key,min(episode_key) episode_key,min(shot) shot,min(kind) kind,min(sha256) sha256,
                   min(bytes) bytes,min(created_at)::text created_at,
                   exists(select 1 from episode_director_shot_lock l join remotion_render r on r.id=l.render_id
                           where r.video_object_key=owned.object_key) locked
              from owned group by object_key
            having bool_and(retired) and count(distinct (sha256,bytes))=1
            order by 2,3,4 desc,7,1
            """.formatted(RetiredEpisodes.SQL_LIST);

    private final JdbcClient jdbc;
    private final MediaObjectStore store;

    public RetiredMediaService(JdbcClient jdbc, MediaObjectStore store) {
        this.jdbc = jdbc;
        this.store = store;
    }

    public record Item(String episodeKey, String shot, String kind, long bytes, String createdAt, boolean locked) {}
    public record Inventory(int files, long bytes, String digest, List<Item> items) {}
    public record Deletion(Boolean confirmPermanentDelete, String digest) {}
    private record Stored(String key, String sha256, Item item) {}

    public Inventory inventory() {
        return describe(present());
    }

    /** Deletes exactly the files the Director saw: the digest covers every key, hash and size of that list. */
    public Inventory delete(Deletion request, UUID audit) {
        if (request == null || !Boolean.TRUE.equals(request.confirmPermanentDelete()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Permanent deletion must be confirmed.");
        var actor = DirectorIdentity.requireDirector();
        List<Stored> files = present();
        Inventory shown = describe(files);
        if (!shown.digest().equals(request.digest()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The list changed. Nothing was deleted. Check it again.");
        refuseWhileScheduled();
        log.info("Retired media deletion started: files={} bytes={} digest={} audit={} actor={}",
                shown.files(), shown.bytes(), shown.digest(), audit, actor.auditName());
        long deleted = files.parallelStream()
                .filter(file -> store.deleteRetired(file.key(), file.sha256(), file.item().bytes())).count();
        log.info("Retired media deletion finished: deleted={} audit={}", deleted, audit);
        return inventory();
    }

    private void refuseWhileScheduled() {
        if (jdbc.sql("select exists(select 1 from scheduled_post s join episode_package_import p on p.id=s.package_id"
                + " where s.state in ('SCHEDULED','SENDING','UPLOADED','CHECK') and p.episode_key in " + RetiredEpisodes.SQL_LIST + ")")
                .query(Boolean.class).single())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A post from these episodes is still scheduled. Nothing was deleted.");
    }

    private List<Stored> present() {
        var actor = DirectorIdentity.requireDirector();
        List<Stored> recorded = jdbc.sql(MEDIA).param("issuer", actor.issuer()).param("subject", actor.subject())
                .query((r, n) -> new Stored(r.getString("object_key"), r.getString("sha256"),
                        new Item(r.getString("episode_key"), r.getString("shot"), r.getString("kind"), r.getLong("bytes"),
                                r.getString("created_at"), r.getBoolean("locked")))).list();
        return recorded.parallelStream().filter(file -> store.exists(file.key())).toList();
    }

    private static Inventory describe(List<Stored> files) {
        String identity = files.stream().map(file -> file.key() + ' ' + file.sha256() + ' ' + file.item().bytes())
                .sorted().collect(Collectors.joining("\n"));
        return new Inventory(files.size(), files.stream().mapToLong(file -> file.item().bytes()).sum(),
                MediaObjectStore.sha256(identity.getBytes(StandardCharsets.UTF_8)), files.stream().map(Stored::item).toList());
    }
}
