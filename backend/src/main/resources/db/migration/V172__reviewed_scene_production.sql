-- Exact owner approval is separate from the paid AI grant and immutable draft.
alter table episode_factory_worker_capability add column reviewed_release_protocol boolean not null default false,
    add column railway_deployment_id text, add column reviewed_baseline boolean not null default false;
create table director_scene_release (
    id uuid primary key,
    revision_id uuid not null,
    run_id uuid not null references ai_engineering_run(id),
    actor_id text not null,
    audit_id uuid not null references ai_control_engineering_audit(id),
    commit_sha text not null check(commit_sha ~ '^[0-9a-f]{40}$'),
    previous_deployment_id uuid not null,
    previous_commit text not null check(previous_commit ~ '^[0-9a-f]{40}$'),
    deployment_id uuid unique,
    state text not null check(state in ('APPROVED','DISPATCHING','PENDING','HEALTHY','BUILD_FAILED','DEPLOY_FAILED','UNCERTAIN','NOT_DISPATCHED')),
    diagnostics text check(length(diagnostics)<=6000),
    created_at timestamptz not null default now(),
    checked_at timestamptz not null default now(),
    unique(audit_id)
);
create unique index director_scene_release_one_active on director_scene_release((1))
    where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN');
create view director_scene_release_input as
select s.id revision_id,s.run_id,s.actor_id,s.shot_id,s.native_episode_id,s.native_shot_key,
       s.root_commit::text root_commit,s.base_commit::text base_commit,s.input_snapshot snapshot
from director_scene_revision s where s.input_snapshot=director_scene_current_snapshot(s)
union all
select s.id,c.run_id,s.actor_id,s.shot_id,null::uuid,null::varchar,s.base_commit::text,s.base_commit::text,
       director_scene_snapshot(s.shot_id)
from ep0072_shot04_source_revision s join ep0072_shot04_source_correction c on c.revision_id=s.id
join ep0072_shot04_current_revision v on v.id=s.id where c.scene_coding_approved;
create view director_scene_ready_release as
select e.*,i.shot_id,i.native_episode_id,i.native_shot_key,i.snapshot
from director_scene_release e join director_scene_release_input i on i.revision_id=e.revision_id and i.run_id=e.run_id and i.actor_id=e.actor_id
join ai_engineering_run r on r.id=e.run_id and r.commit_sha=e.commit_sha
where e.state='HEALTHY' and r.state='READY' and r.phase='DRAFT_PR' and not r.cancel_requested
and not exists(select 1 from director_scene_release newer where newer.state='HEALTHY' and newer.created_at>e.created_at)
and not exists(select 1 from director_scene_release other where other.state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN'))
and exists(select 1 from episode_factory_worker_capability cap where cap.source_commit=e.commit_sha
  and cap.railway_deployment_id=e.deployment_id::text and cap.build_checked and cap.reviewed_release_protocol
  and cap.last_heartbeat_at>now()-interval '120 seconds');
create table director_scene_render(
    render_id uuid primary key references remotion_render(id),
    release_id uuid not null references director_scene_release(id),
    revision_id uuid not null,
    actor_id text not null,
    audit_id uuid not null references ai_control_engineering_audit(id),
    original_render_id uuid references remotion_render(id),
    manifest jsonb not null,
    created_at timestamptz not null default now(),
    unique(release_id)
);
create function director_scene_render_admitted(render uuid,props jsonb) returns boolean language sql stable as $$
 select exists(select 1 from director_scene_render q join director_scene_ready_release e on e.id=q.release_id
    where q.render_id=render and q.manifest=props and q.revision_id=e.revision_id and q.actor_id=e.actor_id
      and props->>'sourceRevisionId'=e.revision_id::text and props->>'reviewedReleaseId'=e.id::text
      and props->>'expectedSourceCommit'=e.commit_sha and props->>'voiceTakeId'=e.snapshot->>'take'
      and props->>'audioSha256'=e.snapshot->>'audio'
      and props->>'directorCpuApproved'='true' and props->>'previewOnly'='false')
$$;
create or replace function ep0072_shot04_revision_admitted(props jsonb) returns boolean language sql stable as $$
 select case when props ? 'sourceRevisionId' then exists(
    select 1 from director_scene_render q where q.manifest=props and director_scene_render_admitted(q.render_id,props))
 else not exists(select 1 from episode_director_shot_lock l where l.package_id::text=props->>'packageId' and l.shot_key='SHOT04') end
$$;
