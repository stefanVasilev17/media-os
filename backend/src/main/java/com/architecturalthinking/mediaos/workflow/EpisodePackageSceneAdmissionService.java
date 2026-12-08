package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

/** Internal, owner-scoped admission preflight only. No HTTP mutation or worker claim path. */
@Service
public class EpisodePackageSceneAdmissionService {
    private final JdbcClient jdbc;
    private final EpisodePackageImportService packages;
    private final EpisodePackageScenePlanningService planning;
    public EpisodePackageSceneAdmissionService(JdbcClient jdbc, EpisodePackageImportService packages,
                                               EpisodePackageScenePlanningService planning) {
        this.jdbc=jdbc; this.packages=packages; this.planning=planning;
    }
    public record Review(UUID packageId, String sourceSha256, SceneProductionPreflight.Selection selection,
                         EpisodePackageScenePlanningService.Preview planPreview) {}
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Review inspect(UUID packageId) {
        DirectorIdentity.requireDirector();
        var source=packages.get(packageId); // existing authenticated owner lookup
        if (!SceneProductionPreflight.eligible(source.episodeKey()))
            return new Review(packageId,source.sourceSha256(),SceneProductionPreflight.select(
                    source.episodeKey(),source.shotCount(),List.of(),false,false,false),null);
        var locks=jdbc.sql("""
                select shot_key from episode_director_shot_lock where package_id=:package order by shot_key
                """).param("package",packageId).query(String.class).list();
        boolean film=jdbc.sql("""
                select exists(select 1 from episode_director_film where package_id=:package)
                """).param("package",packageId).query(Boolean.class).single();
        // Observation only: this cannot replace the shared worker's atomic admission/lease.
        boolean active=jdbc.sql("""
                select exists(select 1 from remotion_render where status in ('QUEUED','RUNNING'))
                """).query(Boolean.class).single();
        // Both existing native packageId props and legacy factory runId linkage are included.
        boolean prior=jdbc.sql("""
                select exists(select 1 from remotion_render r where
                    r.input_props->>'packageId'=:packageText or exists(
                      select 1 from episode_factory_production_run f where f.package_id=:package
                        and f.id::text=r.input_props->>'runId'))
                """).param("packageText",packageId.toString()).param("package",packageId)
                .query(Boolean.class).single();
        var selection=SceneProductionPreflight.select(source.episodeKey(),source.shotCount(),locks,film,active,prior);
        if (!"PLAN_REVIEW_ONLY".equals(selection.status()))
            return new Review(packageId,source.sourceSha256(),selection,null);
        // No client-provided ScenePlan, hashes, booleans or synthetic JSON are accepted.
        var preview=planning.preview(packageId,selection.shotKey());
        if (!packageId.equals(preview.packageId()) || !source.sourceSha256().equals(preview.sourceSha256())
                || !source.episodeKey().equals(preview.episodeKey()) || !selection.shotKey().equals(preview.shotKey()))
            return new Review(packageId,source.sourceSha256(),SceneProductionPreflight.blocked(
                    "BLOCKED",selection.shotKey(),0,"PREVIEW_SOURCE_MISMATCH"),null);
        if (!"PLAN_PREVIEW_ONLY".equals(preview.result().status()) || preview.result().canQueueRender()
                || preview.result().canDispatchAi() || preview.result().plan()==null)
            return new Review(packageId,source.sourceSha256(),new SceneProductionPreflight.Selection(
                    "BLOCKED",selection.shotKey(),0,preview.result().blockers().isEmpty()?
                    List.of("INVALID_READ_ONLY_PREVIEW"):List.copyOf(preview.result().blockers()),false),null);
        return new Review(packageId,source.sourceSha256(),selection,preview);
    }
}
