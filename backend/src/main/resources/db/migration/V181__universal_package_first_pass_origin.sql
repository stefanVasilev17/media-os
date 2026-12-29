-- Separate first-pass imported package origin. No historical receipt or media is changed.
-- A current input manifest is derived exclusively from the imported source, selected
-- voice and canonical ordered predecessor locks. Never reuse the predecessor as the target origin.
create view universal_scene_package_first_pass_inputs as
select sh.id shot_id,p.id package_id,sh.shot_key,sh.shot_index,p.episode_key,
       p.director_issuer,p.director_subject,
       'director:'||encode(sha256(convert_to(p.director_issuer,'UTF8')||decode('00','hex')||
                                  convert_to(p.director_subject,'UTF8')),'hex') actor_id,
       rev.revision,rev.narration,rev.voice_direction,sh.original_visual_story::text story,
       t.id voice_take_id,t.audio_sha256::text voice_sha256,t.audio_object_key,t.audio_size_bytes,
       t.duration_seconds,t.generated_alignment::text alignment,
       director_scene_snapshot(sh.id) input_snapshot,
       jsonb_build_object('packageId',p.id,'episodeKey',p.episode_key,'shotKey',sh.shot_key,
           'shotIndex',sh.shot_index,'sourceSha256',p.source_sha256,'scriptRevision',rev.revision,
           'narrationSha256',encode(sha256(convert_to(rev.narration,'UTF8')),'hex'),
           'voiceTakeId',t.id,'voiceSha256',t.audio_sha256,'voiceBytes',t.audio_size_bytes,
           'measuredSeconds',t.duration_seconds,'predecessors',coalesce(prefix.receipts,'[]'::jsonb)) input_manifest,
       prev.id previous_render_id,prev.video_object_key previous_object_key,
       prev.video_sha256::text previous_sha256,prev.video_object_bytes previous_bytes,
       prev.duration_in_frames previous_frames
from episode_package_shot sh
join episode_package_import p on p.id=sh.package_id
join lateral (select * from episode_package_shot_revision x where x.shot_id=sh.id order by x.revision desc limit 1) rev on true
join lateral (select * from episode_package_voice_choice x where x.shot_id=sh.id and x.revision=rev.revision
              order by x.selected_at desc,x.id desc limit 1) choice on true
join episode_package_voice_take t on t.id=choice.take_id and t.shot_id=sh.id and t.revision=rev.revision
left join lateral (
    select jsonb_agg(jsonb_build_object('shotKey',s.shot_key,'renderId',r.id,'sha256',r.video_sha256,
                      'bytes',r.video_object_bytes,'frames',r.duration_in_frames) order by s.shot_index) receipts
    from episode_package_shot s
    join episode_director_shot_lock l on l.package_id=s.package_id and l.shot_key=s.shot_key
    join remotion_render r on r.id=l.render_id
    where s.package_id=p.id and s.shot_index<sh.shot_index
) prefix on true
left join episode_package_shot ps on ps.package_id=p.id and ps.shot_index=sh.shot_index-1
left join episode_director_shot_lock pl on pl.package_id=p.id and pl.shot_key=ps.shot_key
left join remotion_render prev on prev.id=pl.render_id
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
  and not exists(select 1 from episode_package_voice_request q where q.shot_id=sh.id and q.status in ('IN_FLIGHT','UNCERTAIN'))
  and (select count(*) from episode_director_shot_lock l where l.package_id=p.id)=sh.shot_index-1
  and (select count(*) from episode_package_shot s where s.package_id=p.id and s.shot_index<sh.shot_index)=sh.shot_index-1
  and not exists(
      select 1 from episode_package_shot s
      left join episode_director_shot_lock l on l.package_id=s.package_id and l.shot_key=s.shot_key
      left join remotion_render r on r.id=l.render_id
      where s.package_id=p.id and s.shot_index<sh.shot_index
        and not coalesce(r.status='SUCCEEDED' and r.profile='REVIEW' and r.episode_id is null
          and r.input_props->>'packageId'=p.id::text and r.input_props->>'shotKey'=s.shot_key
          and r.input_props->>'sourceSha256'=p.source_sha256 and r.width=1920 and r.height=1080 and r.fps=30
          and r.duration_in_frames>0 and r.video_object_key='mediaos/media/video/v1/'||r.id||'.mp4'
          and r.video_sha256 ~ '^[a-f0-9]{64}$' and r.video_object_bytes between 1024 and 268435456
          and r.video_storage_verified_at is not null,false))
  and not exists(
      select 1 from episode_director_film f where f.package_id=p.id
        and (f.shot_count>=sh.shot_index or f.render_ids is distinct from (
             select string_agg(l.render_id::text,',' order by s.shot_index)
             from episode_package_shot s join episode_director_shot_lock l
             on l.package_id=s.package_id and l.shot_key=s.shot_key
             where s.package_id=p.id and s.shot_index<=f.shot_count)));

create table universal_scene_package_first_pass_origin (
    stream_id uuid primary key references universal_scene_stream(id) on delete restrict,
    seed_source_revision_id uuid not null unique references director_scene_revision(id) on delete restrict,
    voice_take_id uuid not null references episode_package_voice_take(id) on delete restrict,
    voice_sha256 text not null check(voice_sha256 ~ '^[a-f0-9]{64}$'),
    frames integer not null check(frames between 2 and 108000),
    audio_offset_frames integer not null check(audio_offset_frames in (0,54)),
    cues_json text not null check(octet_length(cues_json) between 2 and 32768),
    cues_sha256 text not null check(cues_sha256=encode(sha256(convert_to(cues_json,'UTF8')),'hex')),
    source_cues jsonb not null check(jsonb_typeof(source_cues)='array'),
    input_snapshot jsonb not null check(jsonb_typeof(input_snapshot)='object'),
    input_manifest jsonb not null check(jsonb_typeof(input_manifest)='object'),
    check(input_snapshot->>'audio' is not distinct from voice_sha256),
    check(input_snapshot->>'take' is not distinct from voice_take_id::text),
    check(jsonb_typeof(cues_json::jsonb)='array')
);
create trigger universal_scene_package_first_pass_origin_immutable
before update or delete on universal_scene_package_first_pass_origin
for each row execute function universal_scene_immutable();

create function universal_scene_package_first_pass_origin_verify() returns trigger language plpgsql as $$
begin
    if not exists(
        select 1 from universal_scene_stream s
        join director_scene_revision d on d.id=new.seed_source_revision_id and d.shot_id=s.shot_id and d.actor_id=s.actor_id
        join production_preflight_audit a on a.id=d.audit_id and a.passed
        join universal_scene_package_first_pass_inputs c on c.shot_id=s.shot_id and c.actor_id=s.actor_id
        where s.id=new.stream_id and s.head_version is null and d.run_id is null and d.parent_run_id is null
          and d.root_commit=d.base_commit and d.input_snapshot=new.input_snapshot and c.input_snapshot=new.input_snapshot
          and c.input_manifest=new.input_manifest and c.voice_take_id=new.voice_take_id and c.voice_sha256=new.voice_sha256
          and a.action_key=upper('POST__API_V1_EPISODE_PACKAGES_'||replace(c.package_id::text,'-','_')||
                       '_SHOTS_'||c.shot_key||'_SCENE_CHAT_CODING_REVISIONS')
          and new.audio_offset_frames=case when c.shot_index=1 then 0 else 54 end
          and new.frames=new.audio_offset_frames+ceil(c.duration_seconds*30)
          and jsonb_array_length(new.cues_json::jsonb)=jsonb_array_length(c.story::jsonb->'visualBeats')
          and jsonb_array_length(new.source_cues)=jsonb_array_length(new.cues_json::jsonb)
          and not exists(select 1 from jsonb_array_elements(new.source_cues) with ordinality b(value,idx)
             where b.value->>'sourceId' is distinct from c.story::jsonb->'visualBeats'->(b.idx::int-1)->>'beatId'
                or b.value->>'anchor' is distinct from c.story::jsonb->'visualBeats'->(b.idx::int-1)->>'cueAnchor'
                or b.value-'sourceId' is distinct from new.cues_json::jsonb->(b.idx::int-1))
          and not exists(select 1 from universal_scene_package_origin o where o.stream_id=s.id)
          and not exists(select 1 from universal_scene_timing o where o.stream_id=s.id)
          and not exists(select 1 from remotion_render r where r.input_props->>'packageId'=c.package_id::text
                        and r.input_props->>'shotKey'=c.shot_key)
          and not exists(select 1 from director_scene_revision previous_revision where previous_revision.shot_id=s.shot_id and previous_revision.run_id is not null)
    ) then raise exception 'Current first-pass package source required' using errcode='23514'; end if;
    return new;
end
$$;
create trigger universal_scene_package_first_pass_origin_insert
before insert on universal_scene_package_first_pass_origin
for each row execute function universal_scene_package_first_pass_origin_verify();

-- Revalidate all immutable first-pass source inputs, including the complete predecessor prefix.
-- This predicate authorizes graph editing only; it is deliberately not render admission.
create function universal_scene_package_first_pass_current(stream uuid) returns boolean language sql stable as $$
select exists(
    select 1 from universal_scene_package_first_pass_origin o
    join universal_scene_stream s on s.id=o.stream_id
    join universal_scene_package_first_pass_inputs c on c.shot_id=s.shot_id and c.actor_id=s.actor_id
    where o.stream_id=stream and c.input_snapshot=o.input_snapshot and c.input_manifest=o.input_manifest
      and c.voice_take_id=o.voice_take_id and c.voice_sha256=o.voice_sha256
)
$$;

create or replace function universal_scene_package_head_guard() returns trigger language plpgsql as $$
begin
    if new.shot_id is not null and not exists(
        select 1 from universal_scene_package_origin o join universal_scene_version v
          on v.stream_id=o.stream_id and v.id=new.head_version
        join universal_scene_package_origin_candidate c on c.render_id=o.origin_render_id and c.release_id=o.origin_release_id
           and c.shot_id=new.shot_id and c.actor_id=new.actor_id
        where o.stream_id=new.id and o.input_snapshot=v.input_snapshot and o.input_snapshot=c.snapshot
          and v.graph_json::jsonb->>'frames'=o.frames::text
          and (old.head_version is not null or v.source_revision_id=o.seed_source_revision_id)
    ) and not exists(
        select 1 from universal_scene_package_first_pass_origin o join universal_scene_version v
          on v.stream_id=o.stream_id and v.id=new.head_version
        where o.stream_id=new.id and universal_scene_package_first_pass_current(new.id)
          and v.input_snapshot=o.input_snapshot and v.graph_json::jsonb->>'frames'=o.frames::text
          and v.graph_json::jsonb->>'voiceSha256'=o.voice_sha256
          and (old.head_version is not null or (v.source_revision_id=o.seed_source_revision_id and v.run_id is null))
    ) then raise exception 'Current immutable package origin required' using errcode='23514'; end if;
    return new;
end
$$;

create or replace function universal_scene_head_forward() returns trigger language plpgsql as $$
declare v universal_scene_version%rowtype;
    parent_graph jsonb;
begin
    if row(new.id,new.actor_id,new.shot_id,new.native_episode_id,new.native_shot_key,new.created_at)
        is distinct from row(old.id,old.actor_id,old.shot_id,old.native_episode_id,old.native_shot_key,old.created_at)
        or new.head_version is null or new.head_version is not distinct from old.head_version then
        raise exception 'Invalid universal scene head mutation' using errcode='23514';
    end if;
    select * into v from universal_scene_version where stream_id=new.id and id=new.head_version;
    if not found or v.parent_version is distinct from old.head_version then
        raise exception 'Stale universal scene head' using errcode='23514';
    end if;
    -- Recheck the actual source and immutable timing at the promotion boundary.
    if not exists(
        select 1 from director_scene_revision d join production_preflight_audit a on a.id=d.audit_id and a.passed
        where d.id=v.source_revision_id and d.actor_id=new.actor_id
          and d.shot_id is not distinct from new.shot_id
          and d.native_episode_id is not distinct from new.native_episode_id
          and d.native_shot_key is not distinct from new.native_shot_key
          and d.root_commit::text=v.root_commit and d.input_snapshot=v.input_snapshot
          and d.input_snapshot=director_scene_current_snapshot(d)
          and d.input_snapshot->>'lock' is null and d.input_snapshot->>'take' is not null
          and (not exists(select 1 from episode_package_shot sh join episode_director_film f on f.package_id=sh.package_id where sh.id=d.shot_id) or universal_scene_package_predecessor_chain(d.shot_id) or universal_scene_package_first_pass_current(new.id))
          and not exists(select 1 from director_scene_review_lock l join director_scene_revision sr on sr.id=l.revision_id
              where sr.shot_id=d.shot_id or (sr.native_episode_id=d.native_episode_id and sr.native_shot_key=d.native_shot_key))
          and not exists(select 1 from director_scene_review_lock l join ep0072_shot04_source_revision er on er.id=l.revision_id
              where er.shot_id=d.shot_id)
    ) then
        raise exception 'Current unlocked source snapshot required' using errcode='23514';
    end if;
    if old.head_version is not null then
        select graph_json::jsonb into strict parent_graph from universal_scene_version
            where stream_id=new.id and id=old.head_version;
        if v.graph_json::jsonb->'frames' is distinct from parent_graph->'frames'
            or v.graph_json::jsonb->'cueIds' is distinct from parent_graph->'cueIds'
            or v.graph_json::jsonb->>'voiceSha256' is distinct from parent_graph->>'voiceSha256' then
            raise exception 'Protected scene timing changed' using errcode='23514';
        end if;
    end if;
    if v.run_id is not null and not exists(
        select 1 from ai_engineering_run r where r.id=v.run_id and r.actor_id=new.actor_id
        and r.state='RUNNING' and r.phase='UNIVERSAL_SCENE_REVIEWED'
        and r.candidate_sha=v.graph_sha256 and r.reviewed_sha=v.graph_sha256
        and not r.cancel_requested and r.expires_at>now()
        and r.used_calls=2 and not r.publication_started
        and exists(select 1 from universal_scene_edit_grant g where g.run_id=r.id
            and g.source_revision_id=v.source_revision_id and g.stream_id=v.stream_id and g.selected_version=v.parent_version)
        and exists(select 1 from ai_engineering_step a where a.run_id=r.id and a.seq=1
            and a.role='universal_scene_edit' and a.state='COMPLETE'
            and a.result_sha=encode(sha256(convert_to(a.result_json,'UTF8')),'hex'))
        and exists(select 1 from ai_engineering_step a where a.run_id=r.id and a.seq=2
            and a.role='review' and a.state='COMPLETE'
            and a.result_sha=encode(sha256(convert_to(a.result_json,'UTF8')),'hex')
            and a.result_json::jsonb->'approved'='true'::jsonb)
    ) then
        raise exception 'Exact independent graph review required' using errcode='23514';
    end if;
    return new;
end
$$;

