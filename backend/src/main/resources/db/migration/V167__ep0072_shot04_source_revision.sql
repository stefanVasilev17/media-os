-- Visual branches do not replace the shot lock, narration revision, or approved Take.
create table ep0072_shot04_source_revision (
    id uuid primary key,
    shot_id uuid not null references episode_package_shot(id) on delete restrict,
    locked_render_id uuid references remotion_render(id) on delete restrict,
    voice_take_id uuid not null references episode_package_voice_take(id) on delete restrict,
    audio_sha char(64) not null,
    alignment jsonb not null,
    base_commit char(40) not null check (base_commit ~ '^[a-f0-9]{40}$'),
    actor_id text not null,
    audit_id uuid not null references production_preflight_audit(id) on delete restrict,
    created_at timestamptz not null default now()
);
create table ep0072_shot04_source_correction (
    run_id uuid primary key references ai_engineering_run(id) on delete restrict,
    revision_id uuid not null unique references ep0072_shot04_source_revision(id) on delete restrict
);
create index ep0072_shot04_source_revision_shot_idx on ep0072_shot04_source_revision(shot_id, created_at);

-- A fork goes stale if its original lock, current approved Take or cues change.
create view ep0072_shot04_current_revision as
select s.id, shot.package_id, s.voice_take_id, s.audio_sha, s.base_commit, s.actor_id
from ep0072_shot04_source_revision s
join episode_package_shot shot on shot.id=s.shot_id
join episode_package_import p on p.id=shot.package_id
join episode_package_voice_take t on t.id=s.voice_take_id and t.shot_id=s.shot_id
left join episode_director_shot_lock l on l.package_id=p.id and l.shot_key='SHOT04'
where p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68' and p.episode_key='EP0072' and shot.shot_key='SHOT04'
  and l.render_id is not distinct from s.locked_render_id
  and t.generated_alignment=s.alignment and t.audio_sha256=s.audio_sha and t.storage_status='OBJECT_VERIFIED'
  and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.shot_id)
  and t.id=(select take_id from episode_package_voice_choice where shot_id=s.shot_id and revision=t.revision order by selected_at desc,id desc limit 1)
  and not exists(select 1 from episode_package_voice_request where shot_id=s.shot_id and status in ('IN_FLIGHT','UNCERTAIN'));

create view ep0072_shot04_renderable_revision as
select s.id, s.package_id, s.voice_take_id, s.audio_sha, r.commit_sha
from ep0072_shot04_current_revision s
join ep0072_shot04_source_correction c on c.revision_id=s.id
join ai_engineering_run r on r.id=c.run_id and r.actor_id=s.actor_id and r.base_commit=s.base_commit
where r.publication_started and r.production_target is null and r.correction_round=0 and r.state='READY' and r.phase='DRAFT_PR' and r.pr_number>0 and r.commit_sha ~ '^[a-f0-9]{40}$';

create function ep0072_shot04_revision_admitted(props jsonb) returns boolean language sql stable as $$
    select case when props ? 'sourceRevisionId' then exists(
        select 1 from ep0072_shot04_renderable_revision v
        where v.id::text=props->>'sourceRevisionId' and v.package_id::text=props->>'packageId'
          and v.voice_take_id::text=props->>'voiceTakeId' and v.audio_sha=props->>'audioSha256'
          and v.commit_sha=props->>'expectedSourceCommit'
    ) else not exists(select 1 from episode_director_shot_lock l
        where l.package_id::text=props->>'packageId' and l.shot_key='SHOT04') end
$$;
