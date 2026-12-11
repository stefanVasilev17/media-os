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

    /** Owner-scoped metadata snapshot of the existing locked-media pipeline. No writes or dispatch. */
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public AssemblyLineage.Review inspectAssembly(UUID packageId) {
        var actor=DirectorIdentity.requireDirector();
        var source=packages.get(packageId);
        if(!SceneProductionPreflight.eligible(source.episodeKey()))
            return AssemblyLineage.blocked("PROTECTED_OR_SYNTHETIC_EPISODE");
        String raw=jdbc.sql("""
                select original_source_text from episode_package_import
                 where id=:package and director_issuer=:issuer and director_subject=:subject
                """).param("package",packageId).param("issuer",actor.issuer()).param("subject",actor.subject())
                .query(String.class).optional().orElse(null);
        if(raw==null||!EpisodePackageValidator.sha256(raw).equals(source.sourceSha256()))
            return AssemblyLineage.blocked("PACKAGE_SOURCE_MISMATCH");
        var locks=jdbc.sql("""
                select l.shot_key,s.shot_index,l.render_id,r.video_object_key,r.video_sha256,
                       r.video_object_bytes,r.duration_in_frames,r.input_props->>'expectedSourceCommit' as source_commit,
                       t.id as take_id,rev.revision,rev.narration,r.input_props->>'narrationSha256' as narration_sha,
                       t.audio_sha256,t.generated_alignment::text as alignment_json,
                       (r.status='SUCCEEDED' and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                         and r.project_id='11111111-1111-1111-1111-111111111111'::uuid
                         and r.video_data is null and r.video_storage_verified_at is not null
                         and r.video_retention_class in ('DIRECTOR_LOCKED','DIRECTOR_REVIEW_PROTECTED')
                         and r.input_props->>'packageId'=:packageText
                         and r.input_props->>'episodeKey'=:episode
                         and r.input_props->>'shotKey'=l.shot_key
                         and r.input_props->>'sourceSha256'=:sourceSha
                         and r.input_props->'previewOnly'='false'::jsonb
                         and r.input_props->'directorCpuApproved'='true'::jsonb) as render_matches,
                       (t.storage_status='OBJECT_VERIFIED' and t.audio is null
                         and t.audio_object_key like 'mediaos/media/voice/v1/%'
                         and t.audio_size_bytes between 1 and 25165824
                         and t.provider_request_id is not null and length(trim(t.provider_request_id))>0
                         and t.generated_alignment is not null and t.generated_alignment<>'{}'::jsonb
                         and rev.narration=s.original_narration and rev.voice_direction=s.original_voice_direction
                         and t.id::text=r.input_props->>'voiceTakeId'
                         and rev.revision::text=r.input_props->>'scriptRevision'
                         and t.audio_sha256=r.input_props->>'audioSha256'
                         and ceil(t.duration_seconds*30)=r.duration_in_frames
                         and not exists(select 1 from episode_package_voice_request pending
                            where pending.shot_id=s.id and pending.status in ('IN_FLIGHT','UNCERTAIN'))
                         and exists(select 1 from episode_package_voice_request q
                            where q.shot_id=s.id and q.revision=rev.revision and q.status='COMPLETED'
                              and q.completed_at is not null and q.provider_request_id=t.provider_request_id
                              and q.narration_sha256=r.input_props->>'narrationSha256'
                              and q.uploaded_object_key=t.audio_object_key
                              and q.uploaded_object_sha256=t.audio_sha256
                              and q.uploaded_object_bytes=t.audio_size_bytes)) as voice_matches
                  from episode_director_shot_lock l
                  left join episode_package_shot s on s.package_id=l.package_id and s.shot_key=l.shot_key
                  left join remotion_render r on r.id=l.render_id
                  left join lateral (select revision,narration,voice_direction from episode_package_shot_revision
                        where shot_id=s.id order by revision desc limit 1) rev on true
                  left join lateral (select take_id from episode_package_voice_choice
                        where shot_id=s.id and revision=rev.revision order by selected_at desc,id desc limit 1) chosen on true
                  left join episode_package_voice_take t on t.id=chosen.take_id and t.shot_id=s.id and t.revision=rev.revision
                 where l.package_id=:package order by l.shot_key
                """).param("package",packageId).param("packageText",packageId.toString())
                .param("episode",source.episodeKey()).param("sourceSha",source.sourceSha256())
                .query((rs,n)->{
                    String narration=rs.getString("narration"), narrationSha=rs.getString("narration_sha");
                    String alignment=rs.getString("alignment_json");
                    return new AssemblyLineage.LockedShot(rs.getString("shot_key"),rs.getInt("shot_index"),
                            rs.getObject("render_id",UUID.class),rs.getString("video_object_key"),rs.getString("video_sha256"),
                            rs.getLong("video_object_bytes"),rs.getInt("duration_in_frames"),rs.getString("source_commit"),
                            rs.getObject("take_id",UUID.class),rs.getInt("revision"),narrationSha,rs.getString("audio_sha256"),
                            alignment==null?null:EpisodePackageValidator.sha256(alignment),rs.getBoolean("render_matches"),
                            rs.getBoolean("voice_matches")&&narration!=null&&EpisodePackageValidator.sha256(narration).equals(narrationSha));
                }).list();
        var film=jdbc.sql("""
                select film_id,object_key,sha256,byte_count,shot_count,duration_in_frames,render_ids
                  from episode_director_film where package_id=:package
                """).param("package",packageId).query((rs,n)->new AssemblyLineage.Master(rs.getObject("film_id",UUID.class),
                        rs.getString("object_key"),rs.getString("sha256"),rs.getLong("byte_count"),rs.getInt("shot_count"),
                        rs.getInt("duration_in_frames"),rs.getString("render_ids"))).optional().orElse(null);
        return AssemblyLineage.inspect(packageId,source.episodeKey(),source.sourceSha256(),source.shotCount(),locks,film);
    }
}
