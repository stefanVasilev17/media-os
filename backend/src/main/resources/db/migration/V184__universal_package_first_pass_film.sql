-- A new final film never rewrites the original imported film pointer.
create table episode_director_first_pass_film(
  package_id uuid primary key references episode_package_import(id) on delete restrict,
  film_id uuid not null unique,
  object_key text not null, sha256 varchar(64) not null check(sha256 ~ '^[0-9a-f]{64}$'),
  byte_count bigint not null check(byte_count between 1024 and 4294967296),
  shot_count integer not null check(shot_count between 1 and 40),
  render_ids text not null, duration_in_frames integer not null check(duration_in_frames between 1 and 180000),
  created_at timestamptz not null default now()
);
create trigger episode_director_first_pass_film_immutable before update or delete on episode_director_first_pass_film
for each row execute function universal_scene_immutable();

create table episode_director_first_pass_assembly_approval(
  package_id uuid primary key references episode_package_import(id) on delete restrict,
  audit_id uuid not null unique references production_preflight_audit(id) on delete restrict,
  render_ids text not null,
  maximum_frames integer not null check(maximum_frames between 1 and 180000),
  created_at timestamptz not null default now()
);
create trigger episode_director_first_pass_assembly_approval_immutable
before update or delete on episode_director_first_pass_assembly_approval
for each row execute function universal_scene_immutable();

-- Earlier historical sources must match captured immutable predecessor receipts.
create view universal_first_pass_locked_film_source as
select k.package_id,k.shot_key,r.id render_id,r.video_object_key,r.video_sha256,r.video_object_bytes,
       r.duration_in_frames,r.input_props->>'expectedSourceCommit' source_commit,
       r.input_props->>'voiceTakeId' voice_take_id,r.input_props->>'scriptRevision' script_revision
from episode_director_shot_lock k
join episode_package_import p on p.id=k.package_id
join episode_package_shot sh on sh.package_id=p.id and sh.shot_key=k.shot_key
join remotion_render r on r.id=k.render_id
where universal_first_pass_package(k.package_id)
  and r.status='SUCCEEDED' and r.profile='REVIEW' and r.episode_id is null and r.media_type='video/mp4'
  and r.project_id='11111111-1111-1111-1111-111111111111'::uuid
  and r.width=1920 and r.height=1080 and r.fps=30
  and r.input_props->>'packageId'=p.id::text and r.input_props->>'sourceSha256'=p.source_sha256
  and r.input_props->>'shotKey'=sh.shot_key
  and r.video_object_key='mediaos/media/video/v1/'||r.id||'.mp4'
  and r.video_storage_verified_at is not null and r.video_object_bytes between 1024 and 268435456
  and r.video_sha256 ~ '^[0-9a-f]{64}$'
  and (exists(select 1 from universal_scene_first_pass_visual_lock_candidate c where c.package_id=k.package_id
             and c.shot_key=k.shot_key and c.render_id=k.render_id)
    or (not exists(select 1 from universal_scene_package_first_pass_origin o
          join universal_scene_stream s on s.id=o.stream_id where s.shot_id=sh.id)
        and exists(select 1 from universal_scene_package_first_pass_origin o
          join universal_scene_stream s on s.id=o.stream_id
          join episode_package_shot next_shot on next_shot.id=s.shot_id and next_shot.package_id=k.package_id
          cross join lateral jsonb_array_elements(o.input_manifest->'predecessors') b
          where next_shot.shot_index>sh.shot_index and b->>'shotKey'=sh.shot_key
            and b->>'renderId'=r.id::text and b->>'sha256'=r.video_sha256
            and b->>'bytes'=r.video_object_bytes::text and b->>'frames'=r.duration_in_frames::text)));

create view universal_first_pass_assembly_inputs as
select p.id package_id,string_agg(s.render_id::text,',' order by sh.shot_index) render_ids,
  count(*)::int shot_count,sum(s.duration_in_frames)::int frames,sum(s.video_object_bytes) input_bytes
from episode_package_import p join episode_package_shot sh on sh.package_id=p.id
join universal_first_pass_locked_film_source s on s.package_id=p.id and s.shot_key=sh.shot_key
group by p.id,p.shot_count
having count(*)=p.shot_count and count(*)=(select count(*) from episode_director_shot_lock k where k.package_id=p.id);
create function universal_first_pass_assembly_guard() returns trigger language plpgsql as $$
begin
  if not exists(select 1 from universal_first_pass_assembly_inputs i
    join production_preflight_audit a on a.id=new.audit_id and a.passed
    where i.package_id=new.package_id and i.render_ids=new.render_ids and i.frames<=new.maximum_frames
      and a.action_key=upper('POST__API_V1_EPISODE_PACKAGES_'||replace(new.package_id::text,'-','_')||'_FILM_ASSEMBLE'))
  then raise exception 'Exact complete canonical sequence and bounded assembly approval required' using errcode='23514'; end if;
  return new;
end
$$;
create trigger universal_first_pass_assembly_guard before insert on episode_director_first_pass_assembly_approval
for each row execute function universal_first_pass_assembly_guard();
create function universal_first_pass_final_film_guard() returns trigger language plpgsql as $$
begin
  if not exists(select 1 from universal_first_pass_assembly_inputs i
    join episode_director_first_pass_assembly_approval a on a.package_id=i.package_id and a.render_ids=i.render_ids
    where i.package_id=new.package_id and i.render_ids=new.render_ids and i.frames=new.duration_in_frames
      and i.shot_count=new.shot_count and i.frames<=a.maximum_frames)
  then raise exception 'Final film must match authorized immutable source sequence' using errcode='23514'; end if;
  return new;
end
$$;
create trigger universal_first_pass_final_film_guard before insert on episode_director_first_pass_film
for each row execute function universal_first_pass_final_film_guard();
