-- Separate attestation: the new data-only renderer does not claim Linux namespace/cgroup isolation.
-- Existing releases, jobs, voice, LOCKs and financial records are untouched.
alter table episode_factory_worker_capability drop constraint episode_factory_worker_capability_dynamic_runtime_reason_check;
alter table episode_factory_worker_capability add constraint episode_factory_worker_capability_dynamic_runtime_reason_check
 check(dynamic_runtime_reason in ('NOT_REPORTED','DISABLED','ISOLATION_PROBE_FAILED','DYNAMIC_MOUNT_PROBE_FAILED',
 'DYNAMIC_RESOURCE_LIMITS_NOT_PROVEN','DYNAMIC_COMPILER_NOT_PROVEN','DYNAMIC_RUNTIME_PROVEN','DECLARATIVE_RUNTIME_PROVEN'));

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
      and cap.dynamic_runtime_ready and cap.dynamic_runtime_reason in ('DYNAMIC_RUNTIME_PROVEN','DECLARATIVE_RUNTIME_PROVEN')
      and cap.bundled_scenes @> '["EP0072-SHOT04"]'::jsonb
      and cap.last_heartbeat_at>now()-interval '120 seconds'))
);

-- Review revision lock is append-only and separate from all existing canonical SHOT locks.
create table director_scene_review_lock(
    render_id uuid primary key references director_scene_render(render_id),
    revision_id uuid not null unique,
    actor_id text not null,
    audit_id uuid not null unique references ai_control_engineering_audit(id),
    artifact_sha256 text not null check(artifact_sha256 ~ '^[0-9a-f]{64}$'),
    locked_at timestamptz not null default now()
);
