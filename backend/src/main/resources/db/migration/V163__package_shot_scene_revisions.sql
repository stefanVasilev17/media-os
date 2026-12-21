-- Immutable package-scoped visual-only revisions. Historical narration, takes and locks are never copied.
create table episode_package_scene_revision (
    shot_id uuid not null references episode_package_shot(id) on delete restrict,
    revision integer not null check (revision>0),
    voice_take_id uuid not null references episode_package_voice_take(id) on delete restrict,
    voice_revision integer not null check (voice_revision>0),
    input_fingerprint char(64) not null,
    user_message text not null,
    assistant_message text not null,
    visual_direction text not null,
    change_summary text not null,
    actor_issuer text not null,
    actor_subject text not null,
    audit_id uuid not null,
    created_at timestamptz not null default now(),
    primary key(shot_id,revision)
);
create table episode_package_scene_render (
    render_id uuid primary key references remotion_render(id) on delete restrict,
    shot_id uuid not null,
    revision integer not null,
    audit_id uuid not null,
    actor_issuer text not null,
    actor_subject text not null,
    created_at timestamptz not null default now(),
    foreign key(shot_id,revision) references episode_package_scene_revision(shot_id,revision) on delete restrict,
    unique(shot_id,revision)
);

-- A visual-only revision can reuse a previous Director-approved take, not clone or mutate it.
-- New native episode path only; exact text/voice/script identity and current direct approval win.
create view episode_revision_effective_voice as
select target.episode_id,target.shot_key,target.revision as target_revision,chosen.id as take_id
from episode_shot_revision target
join episode e on e.id=target.episode_id
join lateral (
    select v.id
    from episode_revision_voice_take v join episode_shot_revision origin
      on origin.episode_id=v.episode_id and origin.shot_key=v.shot_key and origin.revision=v.shot_revision
    where v.episode_id=target.episode_id and v.shot_key=target.shot_key and v.approved_at is not null
      and origin.status='LOCKED' and origin.revision<=target.revision
      and origin.based_on_script_revision=target.based_on_script_revision
      and origin.narration=target.narration and origin.voice_direction=target.voice_direction
    order by v.shot_revision desc,v.approved_at desc,v.id desc limit 1
) chosen on true
where target.status='LOCKED' and e.episode_number ~ '^EP(009|0[1-9][0-9]|[1-9][0-9]{2})$';
