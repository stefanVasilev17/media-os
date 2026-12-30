-- Admit only the exact settled incident to the existing evidence view. Java must still
-- verify lossless normalization, strict renderer admission, a fresh review and its receipt.
create or replace view universal_scene_saved_patch as
select r.id run_id,r.actor_id,g.source_revision_id,g.stream_id,g.selected_version,
       v.root_commit,d.base_commit::text base_commit,d.input_snapshot,r.instruction,
       v.graph_sha256,p.result_json patch,p.result_sha patch_sha
from ai_engineering_run r
join universal_scene_edit_grant g on g.run_id=r.id
join director_scene_revision d on d.id=g.source_revision_id and d.run_id=r.id and d.actor_id=r.actor_id
join production_preflight_audit a on a.id=d.audit_id and a.passed
join universal_scene_stream s on s.id=g.stream_id and s.actor_id=r.actor_id
join universal_scene_version v on v.stream_id=g.stream_id and v.id=g.selected_version
join universal_scene_settled_step p on p.run_id=r.id and p.seq=1 and p.role='universal_scene_edit'
where r.state='BLOCKED' and r.phase='UNIVERSAL_SCENE_EDIT'
  and (r.summary ~ '^Universal scene PATCH_VALIDATION rejected \[GRAPH_SCHEMA(/[A-Z0-9_]+)?\]; no source fallback or automatic retry\.
  and r.max_calls=3 and r.used_calls=1 and r.production_target is null
  and not r.universal_recovery and r.recovery_source_run is null
  and not r.cancel_requested and not r.publication_started
  and r.candidate_json is null and r.candidate_sha is null and r.reviewed_sha is null
  and r.base_commit=d.base_commit::text and d.base_commit=d.root_commit
  and v.root_commit=d.root_commit::text and v.input_snapshot=d.input_snapshot
  and v.graph_sha256=encode(sha256(convert_to(v.graph_json,'UTF8')),'hex')
  and s.shot_id is not distinct from d.shot_id
  and s.native_episode_id is not distinct from d.native_episode_id
  and s.native_shot_key is not distinct from d.native_shot_key
  and not exists(select 1 from ai_engineering_step extra where extra.run_id=r.id and extra.seq<>1)
  and not exists(select 1 from universal_scene_version rejected where rejected.run_id=r.id);


    or (r.id='d0004a29-b146-4bc5-95b4-ae5ccbc8f552'
        and p.result_sha='cba68ac19d6dcce41f614fab69dd27fb306026616832630b0c158843524556db'
        and p.model='deepseek-v4-pro'
        and r.summary='Universal scene PATCH_VALIDATION rejected [GRAPH_JSON]; no source fallback or automatic retry.'))
  and r.max_calls=3 and r.used_calls=1 and r.production_target is null
  and not r.universal_recovery and r.recovery_source_run is null
  and not r.cancel_requested and not r.publication_started
  and r.candidate_json is null and r.candidate_sha is null and r.reviewed_sha is null
  and r.base_commit=d.base_commit::text and d.base_commit=d.root_commit
  and v.root_commit=d.root_commit::text and v.input_snapshot=d.input_snapshot
  and v.graph_sha256=encode(sha256(convert_to(v.graph_json,'UTF8')),'hex')
  and s.shot_id is not distinct from d.shot_id
  and s.native_episode_id is not distinct from d.native_episode_id
  and s.native_shot_key is not distinct from d.native_shot_key
  and not exists(select 1 from ai_engineering_step extra where extra.run_id=r.id and extra.seq<>1)
  and not exists(select 1 from universal_scene_version rejected where rejected.run_id=r.id);

