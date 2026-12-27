-- The original one-SHOT film pointer is immutable, even after SHOT02/03 LOCK.
-- Only this exact protected prefix is compatible with an unlocked SHOT04 graph.
create function package_v8_prefix_preserved(target uuid) returns boolean language sql stable as $$
    select exists(select 1 from episode_package_shot sh
        join episode_package_import p on p.id=sh.package_id
        join episode_director_film f on f.package_id=p.id
        join remotion_render r on r.id='f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4'::uuid
        where sh.id=target and sh.shot_key='SHOT04' and p.episode_key='EP0072'
          and p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid
          and p.source_sha256='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'
          and r.status='SUCCEEDED' and r.profile='REVIEW' and r.duration_in_frames=929
          and r.input_props->>'expectedSourceCommit'='8c17ae141f970610c1299475aab00ca82458b91e'
          and r.input_props->>'packageId'=p.id::text and r.input_props->>'shotKey'='SHOT01'
          and f.shot_count=1 and f.render_ids=r.id::text and f.duration_in_frames=r.duration_in_frames
          and f.object_key=r.video_object_key and f.sha256=r.video_sha256 and f.byte_count=r.video_object_bytes
          and (select count(*) from episode_director_shot_lock l where l.package_id=p.id)=3
          and exists(select 1 from episode_director_shot_lock l where l.package_id=p.id and l.shot_key='SHOT01' and l.render_id=r.id)
          and exists(select 1 from episode_director_shot_lock l where l.package_id=p.id and l.shot_key='SHOT02' and l.render_id='2c67e4b3-45e2-4fc5-a479-a233ba4005ec'::uuid)
          and exists(select 1 from episode_director_shot_lock l where l.package_id=p.id and l.shot_key='SHOT03' and l.render_id='78328b4d-6d3f-48e9-8ea9-5dc4beb86500'::uuid))
$$;

-- EX01: package timing uses the original package take, never a copied native voice.
-- Preserve V178 tables, all existing native render gates and every historical artifact.
create table universal_scene_package_origin (
    stream_id uuid primary key references universal_scene_stream(id) on delete restrict,
    historical_render_id uuid not null unique references director_scene_render(render_id) on delete restrict,
    voice_take_id uuid not null references episode_package_voice_take(id) on delete restrict,
    historical_candidate_sha text not null check(historical_candidate_sha ~ '^[0-9a-f]{64}$'),
    artifact_sha256 text not null check(artifact_sha256 ~ '^[0-9a-f]{64}$'),
    plan_json text not null check(octet_length(plan_json) between 2 and 56000),
    plan_sha256 text not null check(plan_sha256=encode(sha256(convert_to(plan_json,'UTF8')),'hex')),
    frames integer not null check(frames between 55 and 9054),
    cues_json text not null check(octet_length(cues_json) between 2 and 32768),
    cues_sha256 text not null check(cues_sha256=encode(sha256(convert_to(cues_json,'UTF8')),'hex')),
    input_snapshot jsonb not null check(jsonb_typeof(input_snapshot)='object'),
    check(input_snapshot->>'take' is not distinct from voice_take_id::text),
    check(input_snapshot->>'audio' is not null and input_snapshot->>'audio' ~ '^[0-9a-f]{64}$'),
    check(input_snapshot->>'lock' is null),
    check(jsonb_typeof(cues_json::jsonb)='array'),
    check(plan_json::jsonb->>'version' is not distinct from '8'),
    check(plan_json::jsonb='{"version":8,"background":"#00132F","accent":"#4FEFF2","layout":"balanced","heading":"ONE CHECKER, MANY CARDS","flowStyle":"packets","modules":[{"title":"Card sends proof","detail":"Secret stays in chip"},{"title":"System checks","detail":"Check the signature"},{"title":"Card verified","detail":"Fresh proof only"}],"resultWidth":360}'::jsonb)
);
create trigger universal_scene_package_origin_immutable before update or delete on universal_scene_package_origin
    for each row execute function universal_scene_immutable();

-- The exact successful reviewed artifact is the sole supported initial package origin.
-- No reference to the old worker heartbeat: that deployment is historical, not current admission.
create view universal_scene_package_v8_origin_evidence as
select sh.id shot_id,q.actor_id,q.render_id,q.revision_id,q.manifest,
       d.root_commit::text historical_root,e.commit_sha historical_commit,e.runtime_commit,
       e.dynamic_candidate_json,e.dynamic_candidate_sha,r.video_object_key,r.video_sha256,r.video_object_bytes,
       r.duration_in_frames, i.snapshot
from director_scene_render q
join director_scene_release e on e.id=q.release_id and e.revision_id=q.revision_id and e.actor_id=q.actor_id
join director_scene_revision d on d.id=q.revision_id and d.actor_id=q.actor_id and d.run_id=e.run_id
join director_scene_release_input i on i.revision_id=d.id and i.run_id=e.run_id and i.actor_id=q.actor_id
join ai_engineering_run a on a.id=e.run_id and a.actor_id=q.actor_id and a.commit_sha=e.commit_sha
join remotion_render r on r.id=q.render_id
join episode_package_shot sh on sh.id=d.shot_id
join episode_package_import p on p.id=sh.package_id
where q.render_id='18fb8b32-b538-40c9-bc83-fb8c79680129'::uuid
  and p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid and p.episode_key='EP0072' and sh.shot_key='SHOT04'
  and p.source_sha256='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'
  and i.snapshot=director_scene_snapshot(sh.id) and i.snapshot->>'lock' is null
  and e.commit_sha='8ac399b51b60fd32f73b513b9205e73654cd2c9a'
  and e.runtime_commit='815871a5699aef0b10c95bb3d1602860037807ed' and e.state='HEALTHY'
  and a.state='READY' and a.phase='DRAFT_PR' and a.candidate_sha=a.reviewed_sha
  and not a.cancel_requested and a.publication_started and a.pr_number>0
  and e.dynamic_candidate_sha=encode(sha256(convert_to(e.dynamic_candidate_json,'UTF8')),'hex')
  and r.project_id='11111111-1111-1111-1111-111111111111'::uuid and r.episode_id is null
  and r.status='SUCCEEDED' and r.profile='REVIEW' and r.media_type='video/mp4'
  and r.composition_id='EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL' and r.input_props=q.manifest
  and r.width=1920 and r.height=1080 and r.fps=30
  and r.video_object_key is not null and r.video_sha256 ~ '^[0-9a-f]{64}$' and r.video_object_bytes>=1024
  and q.manifest->>'sourceRevisionId'=q.revision_id::text and q.manifest->>'reviewedReleaseId'=e.id::text
  and q.manifest->>'expectedSourceCommit'=e.runtime_commit and q.manifest->>'dynamicRuntimeCommit'=e.runtime_commit
  and q.manifest->>'dynamicSceneCommit'=e.commit_sha and q.manifest->>'dynamicCandidateSha256'=e.dynamic_candidate_sha
  and q.manifest->>'packageId'=p.id::text and q.manifest->>'episodeKey'=p.episode_key and q.manifest->>'shotKey'=sh.shot_key
  and q.manifest->>'sourceSha256'=p.source_sha256
  and q.manifest->>'narrationSha256'='ac26a52d1c64429f04a5108a1d82930bd4d17c66ada4bc7f941a470ab38dc762'
  and q.manifest->>'voiceTakeId'=i.snapshot->>'take' and q.manifest->>'audioSha256'=i.snapshot->>'audio'
  and q.manifest->>'scriptRevision'=i.snapshot->>'scriptRevision'
  and q.manifest->>'durationInFrames'=r.duration_in_frames::text
  and q.manifest->>'visualContract'='CHALLENGE-PROOF-V1'
  and q.manifest->>'audioOffsetFrames'='54' and jsonb_typeof(q.manifest->'cueFrames')='object'
  and q.manifest->>'previousRenderId'='78328b4d-6d3f-48e9-8ea9-5dc4beb86500'
  and q.manifest->>'previousSourceCommit'='201ae58d7c65018858e13118af43aa2956e3be0f'
  and q.manifest->>'previousVideoSha256'='bf5b578ae084992b96b40009d56f75b600d9308857692be26d42c313ba29eecf'
  and q.manifest->>'previousPngSha256'='28672b36ef94dd31114814824351737888a5f314f8f1cf67564ecda048501239'
  and q.manifest->>'directorCpuApproved'='true' and q.manifest->>'previewOnly'='false'
  and exists(select 1 from episode_director_shot_lock l where l.package_id=p.id and l.shot_key='SHOT03'
      and l.render_id='78328b4d-6d3f-48e9-8ea9-5dc4beb86500'::uuid)
  and package_v8_prefix_preserved(sh.id)
  and not exists(select 1 from director_scene_review_lock l join director_scene_revision v on v.id=l.revision_id where v.shot_id=sh.id);

create function universal_scene_package_origin_guard() returns trigger language plpgsql as $$
begin
    if not exists(
        select 1 from universal_scene_stream s
        join universal_scene_package_v8_origin_evidence e on e.shot_id=s.shot_id and e.actor_id=s.actor_id
        where s.id=new.stream_id and s.head_version is null
          and e.render_id=new.historical_render_id and e.snapshot=new.input_snapshot
          and e.snapshot->>'take'=new.voice_take_id::text
          and e.dynamic_candidate_sha=new.historical_candidate_sha and e.video_sha256=new.artifact_sha256
          and e.duration_in_frames=new.frames
          and not exists(select 1 from remotion_render active
             where active.input_props->>'packageId'=e.manifest->>'packageId'
               and active.input_props->>'shotKey'=e.manifest->>'shotKey' and active.status in ('QUEUED','RUNNING'))
          and not exists(select 1 from remotion_render newer join remotion_render origin on origin.id=e.render_id
             where newer.composition_id=origin.composition_id and newer.input_props->>'packageId'=e.manifest->>'packageId'
               and newer.status='SUCCEEDED' and (newer.created_at,newer.id)>(origin.created_at,origin.id))
    ) then raise exception 'Exact current package render origin required' using errcode='23514'; end if;
    return new;
end
$$;
create trigger universal_scene_package_origin_guard before insert on universal_scene_package_origin
    for each row execute function universal_scene_package_origin_guard();

-- Additional package-only check. Native V178 forward/review guard remains active unchanged.
create function universal_scene_package_head_origin() returns trigger language plpgsql as $$
begin
    if new.shot_id is not null and not exists(
        select 1 from universal_scene_package_origin o
        join universal_scene_version v on v.stream_id=o.stream_id and v.id=new.head_version
        where o.stream_id=new.id and o.input_snapshot=v.input_snapshot
          and v.graph_json::jsonb->>'frames'=o.frames::text
          and v.graph_json::jsonb->>'voiceSha256'=o.input_snapshot->>'audio'
    ) then raise exception 'Immutable package timing and origin required' using errcode='23514'; end if;
    return new;
end
$$;
create trigger universal_scene_package_head_origin before update on universal_scene_stream
    for each row execute function universal_scene_package_head_origin();

-- Keep the existing independent review and forward-only head logic; only replace the package-film predicate.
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
          and (d.shot_id is null or package_v8_prefix_preserved(d.shot_id))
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
