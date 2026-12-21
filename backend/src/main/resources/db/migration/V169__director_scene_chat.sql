-- Keep EP0072's render admission and historical tables unchanged.
create table director_scene_revision (
    id uuid primary key,
    shot_id uuid not null references episode_package_shot(id),
    actor_id text not null,
    audit_id uuid not null references production_preflight_audit(id),
    root_commit char(40) not null check (root_commit ~ '^[a-f0-9]{40}$'),
    base_commit char(40) not null check (base_commit ~ '^[a-f0-9]{40}$'),
    parent_run_id uuid references ai_engineering_run(id),
    run_id uuid unique references ai_engineering_run(id),
    input_snapshot jsonb not null,
    created_at timestamptz not null default now()
);
create index director_scene_revision_shot on director_scene_revision(shot_id, actor_id, created_at desc);

create function director_scene_snapshot(shot uuid) returns jsonb language sql stable as $$
    select jsonb_build_object('scriptRevision',rev.revision,'take',choice.take_id,'audio',take.audio_sha256,
        'cues',take.generated_alignment,'lock',l.render_id,'source',p.source_sha256)
    from episode_package_shot s join episode_package_import p on p.id=s.package_id
    left join lateral (select max(revision) as revision from episode_package_shot_revision where shot_id=s.id) rev on true
    left join lateral (select take_id from episode_package_voice_choice where shot_id=s.id and revision=rev.revision
        order by selected_at desc,id desc limit 1) choice on true
    left join episode_package_voice_take take on take.id=choice.take_id
    left join episode_director_shot_lock l on l.package_id=p.id and l.shot_key=s.shot_key
    where s.id=shot
$$;

create view director_scene_run as
select run_id,revision_id,scene_coding_approved as approved from ep0072_shot04_source_correction
union all
select run_id,id,true from director_scene_revision where run_id is not null;
