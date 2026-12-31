-- One data-driven render path for hand-written Remotion scenes (any episode, any SHOT).
-- Voice, cues, predecessor and LOCK state come from universal_scene_package_first_pass_inputs (V181).
-- The scene itself is src/episodes/epNNN/ShotNNGeneratedScene.tsx compiled into the pinned worker.
-- Existing graph, native and V8 admission, receipts, locks and media are unchanged.

-- Single definition of the private render manifest. Java queues exactly this value and
-- the receipt trigger recomputes it, so the two can never drift.
create function authored_scene_manifest(target_shot uuid,target_actor text,cues jsonb,commit text,maximum integer)
returns jsonb language sql stable as $$
select jsonb_build_object('packageFirstPass',true,'authoredScene',true,
    'packageId',c.package_id,'episodeKey',c.episode_key,'shotKey',c.shot_key,
    'workspaceShotKey','SHOT '||substring(c.shot_key from 5),'sourceSha256',c.input_manifest->>'sourceSha256',
    'narrationSha256',c.input_manifest->>'narrationSha256','scriptRevision',c.revision,
    'voiceTakeId',c.voice_take_id,'audioSha256',c.voice_sha256,'voiceBytes',c.audio_size_bytes,
    'audioFrames',ceil(c.duration_seconds*30)::int,
    'audioOffsetFrames',case when c.shot_index=1 then 0 else 54 end,
    'durationInFrames',case when c.shot_index=1 then 0 else 54 end+ceil(c.duration_seconds*30)::int,
    'expectedSourceCommit',commit,'directorCpuApproved',true,'previewOnly',false,
    'nativeBeats','[]'::jsonb,'verifiedCues',cues,'maximumFrames',maximum)
  || case when c.previous_render_id is null then '{}'::jsonb else
    jsonb_build_object('previousRenderId',c.previous_render_id,'previousVideoSha256',c.previous_sha256,
        'previousVideoBytes',c.previous_bytes,'previousFrameCount',c.previous_frames,
        'previousLastEncodedFrame',c.previous_frames-1) end
from universal_scene_package_first_pass_inputs c
where c.shot_id=target_shot and c.actor_id=target_actor
$$;

create table authored_scene_render_receipt(
    render_id uuid primary key references remotion_render(id) on delete restrict,
    shot_id uuid not null references episode_package_shot(id) on delete restrict,
    request_id uuid not null unique,
    audit_id uuid not null unique references production_preflight_audit(id) on delete restrict,
    actor_id text not null, actor_issuer text not null, actor_subject text not null,
    source_commit text not null check(source_commit ~ '^[a-f0-9]{40}$'),
    voice_take_id uuid not null references episode_package_voice_take(id) on delete restrict,
    frames integer not null check(frames between 2 and 9054),
    maximum_frames integer not null check(maximum_frames between 2 and 9054),
    input_manifest jsonb not null check(jsonb_typeof(input_manifest)='object'),
    manifest jsonb not null check(jsonb_typeof(manifest)='object'),
    created_at timestamptz not null default now(),
    check(frames<=maximum_frames)
);
create trigger authored_scene_render_receipt_immutable before update or delete on authored_scene_render_receipt
for each row execute function universal_scene_immutable();

create function authored_scene_render_receipt_verify() returns trigger language plpgsql as $$
begin
    if not exists(
        select 1 from universal_scene_package_first_pass_inputs c
        join production_preflight_audit a on a.id=new.audit_id and a.passed
        join remotion_render r on r.id=new.render_id and r.input_props=new.manifest
        where c.shot_id=new.shot_id and c.actor_id=new.actor_id
          and c.director_issuer=new.actor_issuer and c.director_subject=new.actor_subject
          and c.input_manifest=new.input_manifest and c.voice_take_id=new.voice_take_id
          and a.action_key=upper('POST__API_V1_EPISODE_PACKAGES_'||replace(c.package_id::text,'-','_')||
                       '_SHOTS_'||c.shot_key||'_SCENE_RENDER')
          and new.manifest=authored_scene_manifest(new.shot_id,new.actor_id,new.manifest->'verifiedCues',
                       new.source_commit,new.maximum_frames)
          and new.manifest->>'durationInFrames'=new.frames::text
          and r.project_id='11111111-1111-1111-1111-111111111111'::uuid and r.episode_id is null and r.status='QUEUED'
          and r.composition_id='AT-FACTORY-REVISION-SHOT' and r.engine_version='AT_FACTORY_REVISION_SHOT_V1'
          and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30 and r.duration_in_frames=new.frames
          -- Every approved HEAR -> SEE beat, in its approved order, on a contiguous real provider clock.
          and jsonb_array_length(new.manifest->'verifiedCues')=jsonb_array_length(c.story::jsonb->'visualBeats')
          and jsonb_array_length(new.manifest->'verifiedCues')>0
          and (new.manifest->'verifiedCues'->0->>'startFrame')::int>=(new.manifest->>'audioOffsetFrames')::int
          and not exists(
            select 1 from jsonb_array_elements(new.manifest->'verifiedCues') with ordinality b(value,idx)
            where b.value->>'beatId' is distinct from 'beat-'||b.idx
               or b.value->>'anchor' is distinct from c.story::jsonb->'visualBeats'->(b.idx::int-1)->>'cueAnchor'
               or (b.value->>'endFrame')::int<=(b.value->>'startFrame')::int
               or (b.value->>'endFrame')::int is distinct from
                  coalesce((new.manifest->'verifiedCues'->b.idx::int->>'startFrame')::int,new.frames))
    ) then raise exception 'Current approved authored scene inputs required' using errcode='23514'; end if;
    return new;
end
$$;
create trigger authored_scene_render_receipt_verify before insert on authored_scene_render_receipt
for each row execute function authored_scene_render_receipt_verify();

-- Before LOCK: every approved input must still be current. After LOCK: only that exact render.
create function authored_scene_render_admitted(target uuid,props jsonb,allow_locked boolean)
returns boolean language sql stable as $$
select exists(
    select 1 from authored_scene_render_receipt a
    join remotion_render r on r.id=a.render_id and r.input_props=a.manifest
    join episode_package_shot sh on sh.id=a.shot_id
    where a.render_id=target and a.manifest=props
      and r.project_id='11111111-1111-1111-1111-111111111111'::uuid and r.episode_id is null
      and r.composition_id='AT-FACTORY-REVISION-SHOT' and r.engine_version='AT_FACTORY_REVISION_SHOT_V1'
      and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30 and r.duration_in_frames=a.frames
      and (exists(select 1 from universal_scene_package_first_pass_inputs c
             where c.shot_id=a.shot_id and c.actor_id=a.actor_id and c.input_manifest=a.input_manifest)
        or (allow_locked and r.status='SUCCEEDED' and exists(select 1 from episode_director_shot_lock k
             where k.package_id=sh.package_id and k.shot_key=sh.shot_key and k.render_id=a.render_id)))
)
$$;

-- Removing the marker or the receipt must never allow a legacy fallback.
create or replace function universal_scene_render_required(target uuid, props jsonb) returns boolean language sql stable as $$
    select universal_scene_has_render_marker(props)
      or coalesce(jsonb_typeof(props)='object' and jsonb_exists(props,'authoredScene'),false)
      or exists(select 1 from universal_scene_render_receipt q where q.render_id=target)
      or exists(select 1 from authored_scene_render_receipt a where a.render_id=target)
$$;

-- Claim, progress, voice, predecessor and callback already call this one predicate by name.
alter function universal_scene_first_pass_render_admitted(uuid,jsonb,boolean)
    rename to universal_scene_first_pass_graph_render_admitted;
create function universal_scene_first_pass_render_admitted(target uuid,props jsonb,allow_locked boolean)
returns boolean language sql stable as $$
    select universal_scene_first_pass_graph_render_admitted(target,props,allow_locked)
        or authored_scene_render_admitted(target,props,allow_locked)
$$;

-- Immutable inputs the worker may download for an admitted first-pass render.
create view universal_first_pass_render_source as
select q.render_id,s.shot_id,s.actor_id,o.voice_take_id
from universal_scene_render_receipt q
join universal_scene_package_first_pass_origin o on o.stream_id=q.stream_id
join universal_scene_stream s on s.id=q.stream_id
union all
select a.render_id,a.shot_id,a.actor_id,a.voice_take_id from authored_scene_render_receipt a;

create or replace function universal_first_pass_package(pkg uuid) returns boolean language sql stable as $$
select exists(select 1 from universal_scene_package_first_pass_origin o
    join universal_scene_stream s on s.id=o.stream_id join episode_package_shot sh on sh.id=s.shot_id
    where sh.package_id=pkg)
  or exists(select 1 from authored_scene_render_receipt a join episode_package_shot sh on sh.id=a.shot_id
    where sh.package_id=pkg)
$$;
create function universal_first_pass_shot(pkg uuid,shot text) returns boolean language sql stable as $$
select exists(select 1 from universal_scene_package_first_pass_origin o
    join universal_scene_stream s on s.id=o.stream_id join episode_package_shot sh on sh.id=s.shot_id
    where sh.package_id=pkg and sh.shot_key=shot)
  or exists(select 1 from authored_scene_render_receipt a join episode_package_shot sh on sh.id=a.shot_id
    where sh.package_id=pkg and sh.shot_key=shot)
$$;

-- A completed authored MP4 is locked by the Director's existing canonical LOCK action.
create or replace view universal_scene_first_pass_visual_lock_candidate as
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
  and universal_scene_first_pass_graph_render_admitted(r.id,r.input_props,true)
union all
select p.id,sh.shot_key,a.actor_id,p.director_issuer,p.director_subject,
       r.id,r.video_object_key,r.video_sha256,r.video_object_bytes,r.duration_in_frames,
       a.source_commit,a.voice_take_id,(a.input_manifest->>'scriptRevision')::int
from authored_scene_render_receipt a
join episode_package_shot sh on sh.id=a.shot_id
join episode_package_import p on p.id=sh.package_id and p.director_issuer=a.actor_issuer and p.director_subject=a.actor_subject
join remotion_render r on r.id=a.render_id and r.input_props=a.manifest
where r.status='SUCCEEDED' and r.media_type='video/mp4'
  and r.video_object_key='mediaos/media/video/v1/'||r.id||'.mp4'
  and r.video_object_bytes between 1024 and 268435456 and r.video_storage_verified_at is not null
  and r.video_sha256 ~ '^[0-9a-f]{64}$'
  and authored_scene_render_admitted(r.id,r.input_props,true);

-- Final film: historical SHOTs also match the predecessor receipts captured by authored renders.
create or replace view universal_first_pass_locked_film_source as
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
    or (not universal_first_pass_shot(k.package_id,sh.shot_key)
        and exists(
          select 1 from (
            select s.shot_id,o.input_manifest from universal_scene_package_first_pass_origin o
              join universal_scene_stream s on s.id=o.stream_id
            union all select a.shot_id,a.input_manifest from authored_scene_render_receipt a) later
          join episode_package_shot next_shot on next_shot.id=later.shot_id and next_shot.package_id=k.package_id
          cross join lateral jsonb_array_elements(later.input_manifest->'predecessors') b
          where next_shot.shot_index>sh.shot_index and b->>'shotKey'=sh.shot_key
            and b->>'renderId'=r.id::text and b->>'sha256'=r.video_sha256
            and b->>'bytes'=r.video_object_bytes::text and b->>'frames'=r.duration_in_frames::text)));
