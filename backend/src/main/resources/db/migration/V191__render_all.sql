-- "Render all": one Director approval renders every remaining SHOT of an episode in order.
-- While such a run is open, its own finished SHOT may stand in for a LOCKED predecessor.
-- Packages without an open run keep exactly the V181-V189 behaviour. LOCK stays with the Director.

create table render_all_run(
    id uuid primary key,
    package_id uuid not null references episode_package_import(id) on delete restrict,
    request_id uuid not null unique,
    audit_id uuid not null unique references production_preflight_audit(id) on delete restrict,
    actor_id text not null, actor_issuer text not null, actor_subject text not null,
    source_commit text not null check(source_commit ~ '^[a-f0-9]{40}$'),
    maximum_frames integer not null check(maximum_frames between 2 and 180000),
    state text not null default 'RUNNING' check(state in ('RUNNING','STOPPED','REVIEW','LOCKED','CLOSED')),
    issue text check(length(issue)<=500),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);
-- At most one open run decides the predecessors of a package.
create unique index render_all_run_open on render_all_run(package_id) where state in ('RUNNING','STOPPED','REVIEW');
create function render_all_run_guard() returns trigger language plpgsql as $$
begin
    if tg_op='DELETE' then raise exception 'Render all approvals are permanent' using errcode='23514'; end if;
    if (old.id,old.package_id,old.request_id,old.audit_id,old.actor_id,old.actor_issuer,old.actor_subject,
        old.source_commit,old.maximum_frames,old.created_at) is distinct from
       (new.id,new.package_id,new.request_id,new.audit_id,new.actor_id,new.actor_issuer,new.actor_subject,
        new.source_commit,new.maximum_frames,new.created_at)
      or (old.state<>new.state and not (
            (old.state='RUNNING' and new.state in ('STOPPED','REVIEW'))
         or (old.state in ('STOPPED','REVIEW') and new.state='CLOSED')
         or (old.state='REVIEW' and new.state='LOCKED')))
    then raise exception 'A Render all approval cannot be changed or reopened' using errcode='23514'; end if;
    return new;
end
$$;
create trigger render_all_run_guard before update or delete on render_all_run
for each row execute function render_all_run_guard();
create function render_all_run_verify() returns trigger language plpgsql as $$
begin
    if new.state<>'RUNNING' or not exists(
        select 1 from episode_package_import p join production_preflight_audit a on a.id=new.audit_id and a.passed
        where p.id=new.package_id and p.director_issuer=new.actor_issuer and p.director_subject=new.actor_subject
          and a.action_key=upper('POST__API_V1_EPISODE_PACKAGES_'||replace(p.id::text,'-','_')||'_RENDER_ALL'))
    then raise exception 'Exact audited Director approval required for Render all' using errcode='23514'; end if;
    return new;
end
$$;
create trigger render_all_run_verify before insert on render_all_run
for each row execute function render_all_run_verify();

-- render_id: the MP4 that stands for this SHOT in the run. approved: this run may spend CPU on it once.
create table render_all_shot(
    run_id uuid not null references render_all_run(id) on delete restrict,
    shot_id uuid not null references episode_package_shot(id) on delete restrict,
    voice_take_id uuid not null references episode_package_voice_take(id) on delete restrict,
    approved boolean not null,
    render_id uuid references remotion_render(id) on delete restrict,
    primary key(run_id,shot_id)
);
create function render_all_shot_guard() returns trigger language plpgsql as $$
begin
    if tg_op='DELETE' or (old.run_id,old.shot_id,old.voice_take_id,old.approved) is distinct from
            (new.run_id,new.shot_id,new.voice_take_id,new.approved)
        or not exists(select 1 from render_all_run r where r.id=old.run_id and r.state='RUNNING')
    then raise exception 'The approved SHOT list of Render all is immutable' using errcode='23514'; end if;
    return new;
end
$$;
create trigger render_all_shot_guard before update or delete on render_all_shot
for each row execute function render_all_shot_guard();

-- The MP4 that stands for each SHOT: its canonical LOCK, otherwise the finished MP4 of the open run.
create view first_pass_shot_selection as
select l.package_id,l.shot_key,l.render_id from episode_director_shot_lock l
union all
select r.package_id,s.shot_key,x.render_id
from render_all_run r join render_all_shot x on x.run_id=r.id
join episode_package_shot s on s.id=x.shot_id and s.package_id=r.package_id
join remotion_render v on v.id=x.render_id and v.status='SUCCEEDED'
where r.state in ('RUNNING','STOPPED','REVIEW')
  and not exists(select 1 from episode_director_shot_lock l where l.package_id=r.package_id and l.shot_key=s.shot_key);

-- The approved script and voice of one SHOT, independent of any other SHOT (verbatim V181 conditions).
create view first_pass_shot_voice as
select sh.id shot_id,p.id package_id,sh.shot_key,sh.shot_index,p.episode_key,p.source_sha256,
       p.director_issuer,p.director_subject,
       'director:'||encode(sha256(convert_to(p.director_issuer,'UTF8')||decode('00','hex')||
                                  convert_to(p.director_subject,'UTF8')),'hex') actor_id,
       rev.revision,rev.narration,rev.voice_direction,sh.original_visual_story::text story,
       t.id voice_take_id,t.audio_sha256::text voice_sha256,t.audio_object_key,t.audio_size_bytes,
       t.duration_seconds,t.generated_alignment::text alignment
from episode_package_shot sh
join episode_package_import p on p.id=sh.package_id
join lateral (select * from episode_package_shot_revision x where x.shot_id=sh.id order by x.revision desc limit 1) rev on true
join lateral (select * from episode_package_voice_choice x where x.shot_id=sh.id and x.revision=rev.revision
              order by x.selected_at desc,x.id desc limit 1) choice on true
join episode_package_voice_take t on t.id=choice.take_id and t.shot_id=sh.id and t.revision=rev.revision
where p.schema_version='mediaos.episode-package.v1'
  and p.source_sha256=encode(sha256(convert_to(p.original_source_text,'UTF8')),'hex')
  and p.source_document=p.original_source_text::jsonb
  and p.source_document#>>'{sourceApproval,script}'='DIRECTOR_APPROVED'
  and p.source_document#>>'{sourceApproval,visualStoryline}'='DIRECTOR_APPROVED'
  and p.source_document->'shots'->(sh.shot_index-1)=sh.original_visual_story
  and sh.shot_key='SHOT'||lpad(sh.shot_index::text,2,'0')
  and choice.actor_issuer=p.director_issuer and choice.actor_subject=p.director_subject
  and t.storage_status='OBJECT_VERIFIED' and t.audio_sha256 ~ '^[a-f0-9]{64}$'
  and t.audio_size_bytes between 1 and 25165824 and t.duration_seconds>0
  and t.audio_object_key like 'mediaos/media/voice/v1/'||p.episode_key||'/'||sh.shot_key||'/%'
  and t.generated_alignment->>'mediaos_spoken_script_sha256'=encode(sha256(convert_to(rev.narration,'UTF8')),'hex')
  and ((t.content_type='audio/mpeg' and t.output_format like 'mp3%') or
       (t.content_type='audio/wav' and t.output_format like 'wav%'))
  and not exists(select 1 from episode_package_voice_request q where q.shot_id=sh.id and q.status in ('IN_FLIGHT','UNCERTAIN'));

-- Same columns and same conditions as V181. "Every predecessor LOCKED and nothing later LOCKED" is the same
-- rule as V181's lock count; only the selection above may come from the package's own open run.
create or replace view universal_scene_package_first_pass_inputs as
select c.shot_id,c.package_id,c.shot_key,c.shot_index,c.episode_key,c.director_issuer,c.director_subject,c.actor_id,
       c.revision,c.narration,c.voice_direction,c.story,c.voice_take_id,c.voice_sha256,c.audio_object_key,c.audio_size_bytes,
       c.duration_seconds,c.alignment,
       director_scene_snapshot(c.shot_id) input_snapshot,
       jsonb_build_object('packageId',c.package_id,'episodeKey',c.episode_key,'shotKey',c.shot_key,
           'shotIndex',c.shot_index,'sourceSha256',c.source_sha256,'scriptRevision',c.revision,
           'narrationSha256',encode(sha256(convert_to(c.narration,'UTF8')),'hex'),
           'voiceTakeId',c.voice_take_id,'voiceSha256',c.voice_sha256,'voiceBytes',c.audio_size_bytes,
           'measuredSeconds',c.duration_seconds,'predecessors',coalesce(prefix.receipts,'[]'::jsonb)) input_manifest,
       prev.id previous_render_id,prev.video_object_key previous_object_key,
       prev.video_sha256::text previous_sha256,prev.video_object_bytes previous_bytes,
       prev.duration_in_frames previous_frames
from first_pass_shot_voice c
left join lateral (
    select jsonb_agg(jsonb_build_object('shotKey',s.shot_key,'renderId',r.id,'sha256',r.video_sha256,
                      'bytes',r.video_object_bytes,'frames',r.duration_in_frames) order by s.shot_index) receipts
    from episode_package_shot s
    join first_pass_shot_selection l on l.package_id=s.package_id and l.shot_key=s.shot_key
    join remotion_render r on r.id=l.render_id
    where s.package_id=c.package_id and s.shot_index<c.shot_index
) prefix on true
left join episode_package_shot ps on ps.package_id=c.package_id and ps.shot_index=c.shot_index-1
left join first_pass_shot_selection pl on pl.package_id=c.package_id and pl.shot_key=ps.shot_key
left join remotion_render prev on prev.id=pl.render_id
where not exists(select 1 from episode_director_shot_lock l
      left join episode_package_shot s on s.package_id=l.package_id and s.shot_key=l.shot_key
      where l.package_id=c.package_id and (s.id is null or s.shot_index>=c.shot_index))
  and (select count(*) from episode_package_shot s where s.package_id=c.package_id and s.shot_index<c.shot_index)=c.shot_index-1
  and not exists(
      select 1 from episode_package_shot s
      left join first_pass_shot_selection l on l.package_id=s.package_id and l.shot_key=s.shot_key
      left join remotion_render r on r.id=l.render_id
      where s.package_id=c.package_id and s.shot_index<c.shot_index
        and not coalesce(r.status='SUCCEEDED' and r.profile='REVIEW' and r.episode_id is null
          and r.input_props->>'packageId'=c.package_id::text and r.input_props->>'shotKey'=s.shot_key
          and r.input_props->>'sourceSha256'=c.source_sha256 and r.width=1920 and r.height=1080 and r.fps=30
          and r.duration_in_frames>0 and r.video_object_key='mediaos/media/video/v1/'||r.id||'.mp4'
          and r.video_sha256 ~ '^[a-f0-9]{64}$' and r.video_object_bytes between 1024 and 268435456
          and r.video_storage_verified_at is not null,false))
  and not exists(
      select 1 from episode_director_film f where f.package_id=c.package_id
        and (f.shot_count>=c.shot_index or f.render_ids is distinct from (
             select string_agg(l.render_id::text,',' order by s.shot_index)
             from episode_package_shot s join episode_director_shot_lock l
             on l.package_id=s.package_id and l.shot_key=s.shot_key
             where s.package_id=c.package_id and s.shot_index<=f.shot_count)));

-- A finished SHOT survives a corrected predecessor only after its real first frame was compared
-- with the real last frame of the new predecessor.
create table render_all_handoff(
    previous_render_id uuid not null references remotion_render(id) on delete restrict,
    render_id uuid not null references remotion_render(id) on delete restrict,
    previous_sha256 text not null check(previous_sha256 ~ '^[a-f0-9]{64}$'),
    video_sha256 text not null check(video_sha256 ~ '^[a-f0-9]{64}$'),
    psnr numeric(8,3) not null check(psnr>=0),
    created_at timestamptz not null default now(),
    primary key(previous_render_id,render_id)
);
create trigger render_all_handoff_immutable before update or delete on render_all_handoff
for each row execute function universal_scene_immutable();

-- One audited click per receipt as before, or one audited Render all approval with at most one render per SHOT.
alter table authored_scene_render_receipt add column run_id uuid references render_all_run(id) on delete restrict;
alter table authored_scene_render_receipt drop constraint authored_scene_render_receipt_audit_id_key;
create unique index authored_scene_render_receipt_audit on authored_scene_render_receipt(audit_id) where run_id is null;
create unique index authored_scene_render_receipt_run_shot on authored_scene_render_receipt(run_id,shot_id) where run_id is not null;

create or replace function authored_scene_render_receipt_verify() returns trigger language plpgsql as $$
begin
    if not exists(
        select 1 from universal_scene_package_first_pass_inputs c
        join production_preflight_audit a on a.id=new.audit_id and a.passed
        join remotion_render r on r.id=new.render_id and r.input_props=new.manifest
        where c.shot_id=new.shot_id and c.actor_id=new.actor_id
          and c.director_issuer=new.actor_issuer and c.director_subject=new.actor_subject
          and c.input_manifest=new.input_manifest and c.voice_take_id=new.voice_take_id
          and case when new.run_id is null then
                a.action_key=upper('POST__API_V1_EPISODE_PACKAGES_'||replace(c.package_id::text,'-','_')||
                       '_SHOTS_'||c.shot_key||'_SCENE_RENDER')
                and not exists(select 1 from render_all_run o where o.package_id=c.package_id
                       and o.state in ('RUNNING','STOPPED','REVIEW'))
              else exists(select 1 from render_all_run o join render_all_shot x on x.run_id=o.id and x.shot_id=new.shot_id
                where o.id=new.run_id and o.package_id=c.package_id and o.state='RUNNING' and o.audit_id=new.audit_id
                  and o.actor_id=new.actor_id and o.source_commit=new.source_commit
                  and x.approved and x.voice_take_id=new.voice_take_id
                  and new.frames+(select coalesce(sum(q.frames),0) from authored_scene_render_receipt q where q.run_id=o.id)
                      <=o.maximum_frames) end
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

-- Third branch only: a finished MP4 selected by the open run whose own approved inputs are still current and
-- which was either rendered from this very predecessor or whose first frame was verified against the corrected one. The worker (allow_locked=false) never gets it.
create or replace function authored_scene_render_admitted(target uuid,props jsonb,allow_locked boolean)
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
             where k.package_id=sh.package_id and k.shot_key=sh.shot_key and k.render_id=a.render_id))
        or (allow_locked and r.status='SUCCEEDED' and exists(
             select 1 from universal_scene_package_first_pass_inputs c
             join first_pass_shot_selection s on s.package_id=c.package_id and s.shot_key=c.shot_key and s.render_id=a.render_id
             where c.shot_id=a.shot_id and c.actor_id=a.actor_id
               and c.input_manifest-'predecessors'=a.input_manifest-'predecessors'
               and (a.manifest->>'previousRenderId'=c.previous_render_id::text
                 or exists(select 1 from render_all_handoff h where h.render_id=a.render_id
                   and h.previous_render_id=c.previous_render_id and h.video_sha256=r.video_sha256
                   and h.previous_sha256=c.previous_sha256 and h.psnr>=34)))))
)
$$;

-- V183 guard plus: LOCKs are always written in SHOT order, and an open run LOCKs exactly the MP4s it showed.
create or replace function universal_first_pass_canonical_guard() returns trigger language plpgsql as $$
begin
  if tg_op in ('UPDATE','DELETE') then
    if universal_first_pass_package(old.package_id) then
      raise exception 'Canonical package SHOT locks and original film pointer are immutable' using errcode='23514';
    end if;
    if tg_op='DELETE' then return old; end if;
    return new;
  end if;
  if universal_first_pass_package(new.package_id) then
    if not exists(select 1 from universal_scene_first_pass_visual_lock_candidate c
        where c.package_id=new.package_id and c.shot_key=new.shot_key and c.render_id=new.render_id)
    then raise exception 'Exact immutable visual LOCK required before canonical selection' using errcode='23514'; end if;
    if exists(select 1 from episode_package_shot s join episode_package_shot t on t.package_id=s.package_id and t.shot_key=new.shot_key
        where s.package_id=new.package_id and s.shot_index<t.shot_index
          and not exists(select 1 from episode_director_shot_lock l where l.package_id=s.package_id and l.shot_key=s.shot_key))
    then raise exception 'Earlier SHOTs must be locked first' using errcode='23514'; end if;
    if exists(select 1 from render_all_run r where r.package_id=new.package_id and (r.state='RUNNING'
         or (r.state in ('STOPPED','REVIEW') and not exists(select 1 from first_pass_shot_selection s
              where s.package_id=new.package_id and s.shot_key=new.shot_key and s.render_id=new.render_id))))
    then raise exception 'Only the MP4 shown by the finished Render all can be locked' using errcode='23514'; end if;
  end if;
  return new;
end
$$;

-- The common LOCK may also approve the lossless join of exactly those MP4s.
create or replace function universal_first_pass_assembly_guard() returns trigger language plpgsql as $$
begin
  if not exists(select 1 from universal_first_pass_assembly_inputs i
    join production_preflight_audit a on a.id=new.audit_id and a.passed
    where i.package_id=new.package_id and i.render_ids=new.render_ids and i.frames<=new.maximum_frames
      and a.action_key in (upper('POST__API_V1_EPISODE_PACKAGES_'||replace(new.package_id::text,'-','_')||'_FILM_ASSEMBLE'),
                           upper('POST__API_V1_EPISODE_PACKAGES_'||replace(new.package_id::text,'-','_')||'_RENDER_ALL_LOCK')))
  then raise exception 'Exact complete canonical sequence and bounded assembly approval required' using errcode='23514'; end if;
  return new;
end
$$;
