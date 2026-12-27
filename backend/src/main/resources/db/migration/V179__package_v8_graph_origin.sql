-- Package timing is separate; V178 native voice FK and native admission remain unchanged.
-- No automatic migration of historical data. No existing artifact or LOCK is updated.
alter table episode_factory_worker_capability add column package_v8_build_checked boolean not null default false;

-- The original one-SHOT film pointer is not a full-film LOCK. Admit only the
-- exact three predecessor locks and exact preserved SHOT01 film pointer.
create function universal_scene_package_predecessor_chain(shot uuid) returns boolean language sql stable as $
    select exists(
      select 1 from episode_package_shot sh join episode_package_import p on p.id=sh.package_id
      join episode_director_film f on f.package_id=p.id
      join remotion_render r on r.id='f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4'::uuid
      where sh.id=shot and sh.shot_key='SHOT04' and p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid
        and p.episode_key='EP0072' and p.source_sha256='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'
        and f.shot_count=1 and f.render_ids=r.id::text and f.duration_in_frames=r.duration_in_frames
        and f.object_key=r.video_object_key and f.sha256=r.video_sha256 and f.byte_count=r.video_object_bytes
        and r.status='SUCCEEDED' and r.profile='REVIEW'
        and (select count(*) from episode_director_shot_lock l where l.package_id=p.id)=3
        and exists(select 1 from episode_director_shot_lock l where l.package_id=p.id and l.shot_key='SHOT01' and l.render_id=r.id)
        and exists(select 1 from episode_director_shot_lock l where l.package_id=p.id and l.shot_key='SHOT02'
          and l.render_id='2c67e4b3-45e2-4fc5-a479-a233ba4005ec'::uuid)
        and exists(select 1 from episode_director_shot_lock l where l.package_id=p.id and l.shot_key='SHOT03'
          and l.render_id='78328b4d-6d3f-48e9-8ea9-5dc4beb86500'::uuid)
    )
$;

create view universal_scene_package_origin_candidate as
select d.shot_id,d.actor_id,d.id revision_id,a.id run_id,d.root_commit::text source_root,
       e.commit_sha scene_commit,e.runtime_commit,e.id release_id,e.dynamic_candidate_json candidate_json,
       e.dynamic_candidate_sha candidate_sha,r.id render_id,r.video_sha256,r.video_object_key,r.video_object_bytes,
       r.input_props manifest,r.duration_in_frames frames,d.input_snapshot snapshot
from director_scene_revision d
join ai_engineering_run a on a.id=d.run_id and a.actor_id=d.actor_id
join director_scene_release e on e.revision_id=d.id and e.run_id=a.id and e.actor_id=a.actor_id and e.commit_sha=a.commit_sha
join director_scene_render q on q.release_id=e.id and q.revision_id=d.id and q.actor_id=e.actor_id
join remotion_render r on r.id=q.render_id and r.input_props=q.manifest
join episode_package_shot sh on sh.id=d.shot_id
join episode_package_import p on p.id=sh.package_id
where p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid and p.episode_key='EP0072'
  and p.source_sha256='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'
  and sh.shot_key='SHOT04'
  and d.id='976595a2-60db-4a66-b735-1f2802b491ea'::uuid
  and a.id='9533e225-36d7-4767-880d-b6e394448567'::uuid and a.pr_number=446
  and d.root_commit='acc104edbf27916034dfa601fe32243f95254bcb'
  and e.commit_sha='8ac399b51b60fd32f73b513b9205e73654cd2c9a'
  and e.runtime_commit='815871a5699aef0b10c95bb3d1602860037807ed'
  and r.id='18fb8b32-b538-40c9-bc83-fb8c79680129'::uuid
  and a.state='READY' and a.phase='DRAFT_PR' and a.publication_started and not a.cancel_requested
  and a.candidate_sha=a.reviewed_sha and e.state='HEALTHY'
  and e.dynamic_candidate_sha=encode(sha256(convert_to(e.dynamic_candidate_json,'UTF8')),'hex')
  and r.status='SUCCEEDED' and r.profile='REVIEW' and r.episode_id is null
  and r.project_id='11111111-1111-1111-1111-111111111111'::uuid
  and r.composition_id='EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL'
  and r.width=1920 and r.height=1080 and r.fps=30
  and r.video_object_key is not null and r.video_object_bytes>0 and r.video_sha256 ~ '^[0-9a-f]{64}$'
  and q.manifest->>'packageId'=p.id::text and q.manifest->>'shotKey'='SHOT04'
  and q.manifest->>'sourceRevisionId'=d.id::text and q.manifest->>'reviewedReleaseId'=e.id::text
  and q.manifest->>'expectedSourceCommit'=e.runtime_commit and q.manifest->>'dynamicRuntimeCommit'=e.runtime_commit
  and q.manifest->>'dynamicSceneCommit'=e.commit_sha and q.manifest->>'dynamicCandidateSha256'=e.dynamic_candidate_sha
  and q.manifest->>'voiceTakeId'=d.input_snapshot->>'take' and q.manifest->>'audioSha256'=d.input_snapshot->>'audio'
  and q.manifest->>'narrationSha256'='ac26a52d1c64429f04a5108a1d82930bd4d17c66ada4bc7f941a470ab38dc762'
  and q.manifest->>'sourceSha256'=p.source_sha256 and q.manifest->>'audioOffsetFrames'='54'
  and q.manifest->>'previousRenderId'='78328b4d-6d3f-48e9-8ea9-5dc4beb86500'
  and q.manifest->>'previousVideoSha256'='bf5b578ae084992b96b40009d56f75b600d9308857692be26d42c313ba29eecf'
  and q.manifest->>'previousPngSha256'='28672b36ef94dd31114814824351737888a5f314f8f1cf67564ecda048501239'
  and q.manifest->>'directorCpuApproved'='true' and q.manifest->>'previewOnly'='false'
  and q.manifest->>'durationInFrames'=r.duration_in_frames::text
  and jsonb_typeof(q.manifest->'cueFrames')='object'
  and d.input_snapshot=director_scene_current_snapshot(d) and d.input_snapshot->>'lock' is null
  and universal_scene_package_predecessor_chain(sh.id)
  and not exists(select 1 from director_scene_review_lock l join director_scene_revision x on x.id=l.revision_id where x.shot_id=sh.id)
  and not exists(select 1 from director_scene_review_lock l join ep0072_shot04_source_revision x on x.id=l.revision_id where x.shot_id=sh.id)
  and not exists(select 1 from director_scene_render newer join director_scene_revision nd on nd.id=newer.revision_id
      join remotion_render nr on nr.id=newer.render_id
      where nd.shot_id=sh.id and nr.status='SUCCEEDED' and nr.id<>r.id and nr.created_at>=r.created_at);

create table universal_scene_package_origin (
    stream_id uuid primary key references universal_scene_stream(id) on delete restrict,
    seed_source_revision_id uuid not null unique references director_scene_revision(id) on delete restrict,
    origin_render_id uuid not null unique references remotion_render(id) on delete restrict,
    origin_release_id uuid not null references director_scene_release(id) on delete restrict,
    voice_take_id uuid not null references episode_package_voice_take(id) on delete restrict,
    voice_sha256 text not null check(voice_sha256 ~ '^[0-9a-f]{64}$'),
    frames integer not null check(frames between 55 and 9054),
    cue_frames jsonb not null check(jsonb_typeof(cue_frames)='object'),
    cues_json text not null check(octet_length(cues_json) between 2 and 32768 and jsonb_typeof(cues_json::jsonb)='array'),
    cues_sha256 text not null check(cues_sha256=encode(sha256(convert_to(cues_json,'UTF8')),'hex')),
    plan_json text not null check(octet_length(plan_json) between 2 and 56000 and jsonb_typeof(plan_json::jsonb)='object'
       and plan_json::jsonb->>'version'='8' and plan_json::jsonb->>'resultWidth'='360'),
    plan_sha256 text not null check(plan_sha256=encode(sha256(convert_to(plan_json,'UTF8')),'hex')),
    input_snapshot jsonb not null check(jsonb_typeof(input_snapshot)='object'),
    check(input_snapshot->>'audio' is not distinct from voice_sha256),
    check(input_snapshot->>'take' is not distinct from voice_take_id::text),
    created_at timestamptz not null default now()
);
create trigger universal_scene_package_origin_immutable before update or delete on universal_scene_package_origin
    for each row execute function universal_scene_immutable();

create function universal_scene_package_origin_verify() returns trigger language plpgsql as $$
begin
    if not exists(
        select 1 from universal_scene_stream s join director_scene_revision d on d.id=new.seed_source_revision_id
        join universal_scene_package_origin_candidate o on o.shot_id=s.shot_id and o.actor_id=s.actor_id
        join episode_package_voice_take t on t.id=new.voice_take_id and t.shot_id=s.shot_id
        join production_preflight_audit a on a.id=d.audit_id and a.passed
        where s.id=new.stream_id and s.head_version is null and d.shot_id=s.shot_id and d.actor_id=s.actor_id
          and d.run_id is null and d.base_commit=d.root_commit
          and a.action_key='POST__API_V1_EPISODE_PACKAGES_9DAC04AA_6177_4A24_8F82_3B76D9242C68_SHOTS_SHOT04_SCENE_CHAT_CODING_REVISIONS'
          and new.origin_render_id=o.render_id and new.origin_release_id=o.release_id
          and new.input_snapshot=d.input_snapshot and new.input_snapshot=o.snapshot
          and new.input_snapshot=director_scene_current_snapshot(d)
          and t.audio_sha256=new.voice_sha256 and t.storage_status='OBJECT_VERIFIED'
          and new.frames=o.frames and new.cue_frames=o.manifest->'cueFrames'
          and not exists(select 1 from universal_scene_timing n where n.stream_id=s.id)
    ) then raise exception 'Verified package origin and approved voice required' using errcode='23514'; end if;
    return new;
end
$$;
create trigger universal_scene_package_origin_insert before insert on universal_scene_package_origin
    for each row execute function universal_scene_package_origin_verify();

create function universal_scene_package_head_guard() returns trigger language plpgsql as $$
begin
    if new.shot_id is not null and not exists(
        select 1 from universal_scene_package_origin o join universal_scene_version v
          on v.stream_id=o.stream_id and v.id=new.head_version
        join universal_scene_package_origin_candidate c on c.render_id=o.origin_render_id and c.release_id=o.origin_release_id
           and c.shot_id=new.shot_id and c.actor_id=new.actor_id
        where o.stream_id=new.id and o.input_snapshot=v.input_snapshot and o.input_snapshot=c.snapshot
          and v.graph_json::jsonb->>'frames'=o.frames::text
          and (old.head_version is not null or v.source_revision_id=o.seed_source_revision_id)
    ) then raise exception 'Current immutable package origin required' using errcode='23514'; end if;
    return new;
end
$$;
create trigger universal_scene_package_head_guard before update on universal_scene_stream
    for each row execute function universal_scene_package_head_guard();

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
          and (not exists(select 1 from episode_package_shot sh join episode_director_film f on f.package_id=sh.package_id where sh.id=d.shot_id) or universal_scene_package_predecessor_chain(d.shot_id))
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
