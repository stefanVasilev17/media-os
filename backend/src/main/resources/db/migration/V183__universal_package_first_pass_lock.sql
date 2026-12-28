-- Preserve canonical first-pass identities and all prior locks.
create view universal_scene_first_pass_visual_lock_candidate as
select p.id package_id,sh.shot_key,s.actor_id,p.director_issuer,p.director_subject,
       r.id render_id,r.video_object_key,r.video_sha256,r.video_object_bytes,r.duration_in_frames,
       v.root_commit source_commit,o.voice_take_id,(o.input_manifest->>'scriptRevision')::int script_revision
from universal_scene_render_receipt q
join universal_scene_version v on v.id=q.version_id and v.stream_id=q.stream_id
join universal_scene_stream s on s.id=q.stream_id and s.head_version=v.id and s.actor_id=q.actor_id
join universal_scene_package_first_pass_origin o on o.stream_id=s.id and o.input_snapshot=v.input_snapshot
join episode_package_shot sh on sh.id=s.shot_id
join episode_package_import p on p.id=sh.package_id and p.director_issuer=q.actor_issuer and p.director_subject=q.actor_subject
join director_scene_review_lock l on l.universal_receipt_id=q.render_id and l.revision_id=v.source_revision_id and l.actor_id=s.actor_id
join remotion_render r on r.id=q.render_id and r.input_props=q.manifest and r.video_sha256=l.artifact_sha256
where r.project_id='11111111-1111-1111-1111-111111111111'::uuid and r.episode_id is null
  and r.status='SUCCEEDED' and r.profile='REVIEW' and r.media_type='video/mp4'
  and r.width=1920 and r.height=1080 and r.fps=30 and r.duration_in_frames=o.frames
  and r.video_object_key='mediaos/media/video/v1/'||r.id||'.mp4'
  and r.video_object_bytes between 1024 and 268435456 and r.video_storage_verified_at is not null
  and r.video_sha256 ~ '^[0-9a-f]{64}$'
  and universal_scene_first_pass_render_admitted(r.id,r.input_props,true);

create function universal_first_pass_package(pkg uuid) returns boolean language sql stable as $$
select exists(select 1 from universal_scene_package_first_pass_origin o
  join universal_scene_stream s on s.id=o.stream_id join episode_package_shot sh on sh.id=s.shot_id
  where sh.package_id=pkg)
$$;
create function universal_first_pass_canonical_guard() returns trigger language plpgsql as $$
begin
  if tg_op in ('UPDATE','DELETE') then
    if universal_first_pass_package(old.package_id) then
      raise exception 'Canonical package SHOT locks and original film pointer are immutable' using errcode='23514';
    end if;
    if tg_op='DELETE' then return old; end if;
    return new;
  end if;
  if universal_first_pass_package(new.package_id)
    and not exists(select 1 from universal_scene_first_pass_visual_lock_candidate c
      where c.package_id=new.package_id and c.shot_key=new.shot_key and c.render_id=new.render_id)
  then raise exception 'Exact immutable visual LOCK required before canonical selection' using errcode='23514'; end if;
  return new;
end
$$;
create trigger universal_first_pass_canonical_guard before insert or update or delete on episode_director_shot_lock
for each row execute function universal_first_pass_canonical_guard();
create trigger universal_first_pass_original_film_guard before update or delete on episode_director_film
for each row execute function universal_first_pass_canonical_guard();
