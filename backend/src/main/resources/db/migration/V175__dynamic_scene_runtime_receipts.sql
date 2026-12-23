-- A dynamic scene receipt binds the reviewed source separately from the deployed runtime.
-- No existing release, voice, render, or financial row is updated by this migration.
alter table episode_factory_worker_capability add column dynamic_runtime_ready boolean not null default false,
    add column dynamic_runtime_reason text not null default 'NOT_REPORTED'
        check(dynamic_runtime_reason in ('NOT_REPORTED','DISABLED','ISOLATION_PROBE_FAILED','DYNAMIC_MOUNT_PROBE_FAILED',
            'DYNAMIC_RESOURCE_LIMITS_NOT_PROVEN','DYNAMIC_COMPILER_NOT_PROVEN','DYNAMIC_RUNTIME_PROVEN'));
alter table director_scene_release add column runtime_commit text,
    add column runtime_deployment_id uuid, add column dynamic_candidate_sha text, add column dynamic_candidate_json text,
    add constraint director_scene_release_dynamic_identity check(
      (runtime_commit is null and runtime_deployment_id is null and dynamic_candidate_sha is null and dynamic_candidate_json is null)
      or (runtime_commit is not null and runtime_commit ~ '^[0-9a-f]{40}$' and runtime_deployment_id is not null
          and dynamic_candidate_sha is not null and dynamic_candidate_sha ~ '^[0-9a-f]{64}$'
          and dynamic_candidate_json is not null and octet_length(dynamic_candidate_json) between 1 and 60000
          and state='HEALTHY' and deployment_id is null));
create unique index director_scene_dynamic_once on director_scene_release(run_id,runtime_commit,runtime_deployment_id)
    where runtime_commit is not null;

create or replace view director_scene_ready_release as
select e.id,e.revision_id,e.run_id,e.actor_id,e.audit_id,e.commit_sha,e.previous_deployment_id,e.previous_commit,
    e.deployment_id,e.state,e.diagnostics,e.created_at,e.checked_at,i.shot_id,i.native_episode_id,i.native_shot_key,i.snapshot,
    e.runtime_commit,e.runtime_deployment_id,e.dynamic_candidate_sha,e.dynamic_candidate_json
from director_scene_release e join director_scene_release_input i on i.revision_id=e.revision_id and i.run_id=e.run_id and i.actor_id=e.actor_id
join ai_engineering_run r on r.id=e.run_id and r.commit_sha=e.commit_sha
where e.state='HEALTHY' and r.state='READY' and r.phase='DRAFT_PR' and not r.cancel_requested
and not exists(select 1 from director_scene_release other where other.state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN'))
and (
  (e.runtime_commit is null
    and not exists(select 1 from director_scene_release newer where newer.runtime_commit is null and newer.state='HEALTHY' and newer.created_at>e.created_at)
    and exists(select 1 from episode_factory_worker_capability cap where cap.source_commit=e.commit_sha
      and cap.railway_deployment_id=e.deployment_id::text and cap.build_checked and cap.reviewed_release_protocol
      and cap.last_heartbeat_at>now()-interval '120 seconds'))
  or
  (e.runtime_commit is not null and r.candidate_sha=r.reviewed_sha
    and exists(select 1 from episode_package_shot sh join episode_package_import p on p.id=sh.package_id
      where sh.id=i.shot_id and p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid and p.episode_key='EP0072' and sh.shot_key='SHOT04')
    and exists(select 1 from episode_factory_worker_capability cap where cap.source_commit=e.runtime_commit
      and cap.railway_deployment_id=e.runtime_deployment_id::text and cap.build_checked and cap.reviewed_release_protocol
      and cap.dynamic_runtime_ready and cap.dynamic_runtime_reason='DYNAMIC_RUNTIME_PROVEN'
      and cap.bundled_scenes @> '["EP0072-SHOT04"]'::jsonb
      and cap.last_heartbeat_at>now()-interval '120 seconds'))
);
create or replace function director_scene_render_admitted(render uuid,props jsonb) returns boolean language sql stable as $$
 select exists(select 1 from director_scene_render q join director_scene_ready_release e on e.id=q.release_id
    where q.render_id=render and q.manifest=props and q.revision_id=e.revision_id and q.actor_id=e.actor_id
      and props->>'sourceRevisionId'=e.revision_id::text and props->>'reviewedReleaseId'=e.id::text
      and props->>'voiceTakeId'=e.snapshot->>'take' and props->>'audioSha256'=e.snapshot->>'audio'
      and props->>'directorCpuApproved'='true' and props->>'previewOnly'='false'
      and ((e.runtime_commit is null and props->>'expectedSourceCommit'=e.commit_sha
          and not (props ? 'dynamicRuntimeCommit') and not (props ? 'dynamicCandidateSha256') and not (props ? 'dynamicSceneCommit'))
        or (e.runtime_commit is not null and props->>'expectedSourceCommit'=e.runtime_commit
          and props->>'dynamicRuntimeCommit'=e.runtime_commit and props->>'dynamicSceneCommit'=e.commit_sha
          and props->>'dynamicCandidateSha256'=e.dynamic_candidate_sha)))
$$;

-- Reviewed renders have their own owner-bound engineering audit. Legacy originals retain their original production audit.
-- Audit identity is independent of transient Worker health so an authenticated failure can be recorded.
create function ep0072_shot04_render_audited(render uuid,props jsonb) returns boolean language sql stable as $$
 select case when props ? 'sourceRevisionId' then exists(
    select 1 from director_scene_render q join director_scene_release e on e.id=q.release_id
    join ai_control_engineering_audit a on a.id=q.audit_id and a.actor_id=q.actor_id
    where q.render_id=render and q.manifest=props and q.actor_id=e.actor_id and q.revision_id=e.revision_id
      and props->>'sourceRevisionId'=q.revision_id::text and props->>'reviewedReleaseId'=e.id::text
      and props->>'preflightAuditId'=q.audit_id::text and props->>'expectedSourceCommit'=coalesce(e.runtime_commit,e.commit_sha)
      and props->>'episodeKey'='EP0072' and props->>'shotKey'='SHOT04'
      and props->>'packageId'='9dac04aa-6177-4a24-8f82-3b76d9242c68'
      and props->>'directorCpuApproved'='true' and props->>'previewOnly'='false')
 else exists(select 1 from production_preflight_audit a where a.id::text=props->>'preflightAuditId'
      and a.passed=true and a.action_key='POST__API_V1_EPISODE_PACKAGES_9DAC04AA_6177_4A24_8F82_3B76D9242C68_SHOTS_SHOT04_EP0072_RENDER') end
$$;
