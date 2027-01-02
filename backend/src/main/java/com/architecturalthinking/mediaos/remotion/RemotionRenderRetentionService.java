package com.architecturalthinking.mediaos.remotion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** Releases MP4 payloads of superseded renders. Render metadata and QA history always stay. */
@Component
public class RemotionRenderRetentionService {

    private static final Logger log = LoggerFactory.getLogger(RemotionRenderRetentionService.class);
    private static final UUID PROJECT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final List<UUID> PROTECTED_RENDERS = List.of(
            // Director-LOCKED EP001 masters: SHOT01-09, SHOT10 V8, SHOT11 V5, SHOT12 V5
            UUID.fromString("fd1046d0-6b20-4267-8135-8b67add2ca33"),
            UUID.fromString("7e55c59a-3102-4d4c-b23e-96c68ad1f286"),
            UUID.fromString("3a09dbd5-7ef8-4c0e-9621-12ca8a4b99a0"),
            UUID.fromString("5d8c7db2-b34e-4781-af1a-2aa236691ea5"),
            // Director-LOCKED EP003: SHOT01 V2, SHOT02 V3
            UUID.fromString("b6fd7f30-7c78-414b-a88c-387c0ee8c43a"),
            UUID.fromString("8598d156-438f-4614-a9dd-ce6172233d9b"),
            // EP001 audio reviews: provisional master, headroom QA, sound design V1
            UUID.fromString("e03c87c6-3f68-40cb-adba-24020bca28af"),
            UUID.fromString("96699a27-7615-4ce1-a092-53cdf1e9d1af"),
            UUID.fromString("904b3075-c5ee-49a3-9d3b-7d4a36f8fbf8"));
    private static final int MAX_DELETIONS_PER_RUN = 200;
    private static final int BATCH_SIZE = 8;

    /** Checked when a render is selected and again when its payload is released. */
    private static final String OBSOLETE = """
            r.project_id=:projectId
              and r.status='SUCCEEDED'
              and r.video_data is not null
              and r.id not in (:protectedRenders)
              and r.composition_id <> 'EP003-CUMULATIVE-DIRECTOR-MASTER'
              and not exists (select 1 from visual_shot_lock l where l.render_id=r.id)
              and not exists (select 1 from voice_shot_workflow v where v.remotion_render_id=r.id)
              and not exists (select 1 from episode_shot05_voice_revision_archive archive
                               where archive.remotion_render_id=r.id)
              and not exists (select 1 from remotion_render running
                               where running.project_id=r.project_id
                                 and running.status in ('QUEUED', 'RUNNING')
                                 and running.input_props::text like ('%' || r.id::text || '%'))
              and exists (select 1 from remotion_render newer
                           where newer.project_id=r.project_id
                             and newer.episode_id is not distinct from r.episode_id
                             and newer.composition_id=r.composition_id
                             and newer.status='SUCCEEDED'
                             and newer.video_data is not null
                             and (newer.created_at, newer.id) > (r.created_at, r.id)
                             and (r.composition_id='EP001-Voice-CurrentPreview'
                                  or newer.input_props->>'shotKey'=r.input_props->>'shotKey'
                                     and exists (select 1 from visual_shot_lock approved
                                                  where approved.render_id=newer.id)))
            """;
    private static final String FIND = "select r.id, coalesce(r.size_bytes, 0) as size_bytes from remotion_render r where "
            + OBSOLETE + " order by r.created_at, r.id limit :batchSize";
    private static final String RELEASE =
            "update remotion_render r set video_data=null, size_bytes=null, updated_at=now() where r.id=:id and "
            + OBSOLETE;

    private final JdbcClient jdbc;
    private volatile boolean pausedForStorageExhaustion;

    public RemotionRenderRetentionService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private record Candidate(UUID id, long sizeBytes) {}

    @Scheduled(
            initialDelayString = "${mediaos.render.retention.footprint-initial-delay-ms:20000}",
            fixedDelayString = "${mediaos.render.retention.footprint-interval-ms:86400000}"
    )
    public void logStorageFootprint() {
        try {
            long database = jdbc.sql("select pg_database_size(current_database()) / 1048576")
                    .query(Long.class).single();
            List<String> largest = jdbc.sql("""
                    select relname || '=' || pg_total_relation_size(relid) / 1048576 || ' MB'
                    from pg_statio_user_tables
                    order by pg_total_relation_size(relid) desc, relname
                    limit 8
                    """).query(String.class).list();
            log.info("MediaOS storage: postgres={} MB; largest tables: {}. These are allocated database sizes, not remaining volume space.",
                    database, String.join(", ", largest));
        } catch (Exception error) {
            log.warn("MediaOS storage metrics unavailable: {}", error.getMessage());
        }
    }

    @Scheduled(
            initialDelayString = "${mediaos.render.retention.initial-delay-ms:20000}",
            fixedDelayString = "${mediaos.render.retention.interval-ms:86400000}"
    )
    public void pruneObsoleteRenderVersions() {
        if (pausedForStorageExhaustion) return;
        try {
            releaseObsoletePayloads();
        } catch (Exception error) {
            pausedForStorageExhaustion = true;
            log.error("Automatic render retention paused until the backend is restarted after storage recovery. Preserved all Director-LOCKED assets. Database cleanup must not retry on a full PostgreSQL volume: {}",
                    error.getMessage());
        }
    }

    private void releaseObsoletePayloads() {
        int removed = 0;
        long reclaimedBytes = 0;
        List<Candidate> batch = findObsolete(BATCH_SIZE);
        while (!batch.isEmpty()) {
            for (Candidate candidate : batch) {
                if (!release(candidate)) continue;
                removed++;
                reclaimedBytes += candidate.sizeBytes();
            }
            int remaining = MAX_DELETIONS_PER_RUN - removed;
            batch = remaining > 0 ? findObsolete(Math.min(BATCH_SIZE, remaining)) : List.of();
        }
        if (removed > 0)
            log.info("Remotion retention released {} obsolete MP4 payloads ({} source bytes). Render metadata and QA history were preserved; Director LOCKED and current shot videos remain protected.",
                    removed, reclaimedBytes);
    }

    private List<Candidate> findObsolete(int limit) {
        return jdbc.sql(FIND)
                .param("projectId", PROJECT_ID)
                .param("protectedRenders", PROTECTED_RENDERS)
                .param("batchSize", limit)
                .query((rs, index) -> new Candidate(rs.getObject("id", UUID.class), rs.getLong("size_bytes")))
                .list();
    }

    private boolean release(Candidate candidate) {
        return jdbc.sql(RELEASE)
                .param("id", candidate.id())
                .param("projectId", PROJECT_ID)
                .param("protectedRenders", PROTECTED_RENDERS)
                .update() > 0;
    }
}
