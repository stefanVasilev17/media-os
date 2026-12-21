-- Allow the same coding revision and run ledger to identify a native Director SHOT.
alter table director_scene_revision
    alter column shot_id drop not null,
    add column native_episode_id uuid references episode(id),
    add column native_shot_key varchar(40),
    add constraint director_scene_revision_one_shot check (
        (shot_id is not null and native_episode_id is null and native_shot_key is null)
        or (shot_id is null and native_episode_id is not null and native_shot_key is not null
            and native_shot_key ~ '^SHOT [0-9]{2,3}$'));
create index director_scene_revision_native_shot on director_scene_revision
    (native_episode_id,native_shot_key,actor_id,created_at desc) where native_episode_id is not null;

create function director_native_scene_snapshot(ep uuid, shot text) returns jsonb language sql stable as $$
    select jsonb_build_object('scriptRevision',s.current_revision,'sceneRevision',scene.current_revision,
        'shotRevision',r.revision,'take',v.id,'approvedAt',v.approved_at,'audio',v.audio_sha256,
        'cues',v.generated_alignment,'lock',l.render_id,'lockedArtifact',l.artifact_sha256)
    from production_stage s
    left join production_stage scene on scene.episode_id=s.episode_id and scene.stage_key='SCENE'
    left join lateral (select revision from episode_shot_revision where episode_id=ep and shot_key=shot and status='LOCKED'
        and based_on_script_revision=s.current_revision order by revision desc limit 1) r on true
    left join lateral (select t.id,t.approved_at,t.audio_sha256,t.generated_alignment from episode_revision_voice_take t
        where t.episode_id=ep and t.shot_key=shot and t.approved_at is not null and (t.shot_revision=r.revision or t.id=(
            select take_id from episode_revision_effective_voice where episode_id=ep and shot_key=shot and target_revision=r.revision))
        order by t.shot_revision desc,t.approved_at desc,t.id desc limit 1) v on true
    left join episode_revision_video_lock l on l.episode_id=ep and l.shot_key=shot
    where s.episode_id=ep and s.stage_key='SCRIPT' and s.status='LOCKED' and s.current_revision>0
$$;

create function director_scene_current_snapshot(rev director_scene_revision) returns jsonb language sql stable as $$
    select case when rev.shot_id is not null then director_scene_snapshot(rev.shot_id)
                else director_native_scene_snapshot(rev.native_episode_id,rev.native_shot_key) end
$$;
