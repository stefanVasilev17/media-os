-- Preserve bounded, non-sensitive paid scene response evidence BEFORE JSON parsing.
-- This evidence is not a candidate, approval, render receipt or reusable grant.
create table universal_scene_provider_evidence (
    run_id uuid not null references universal_scene_edit_grant(run_id) on delete restrict,
    seq integer not null check(seq=1),
    call_id uuid not null unique references ai_engineering_step(call_id) on delete restrict,
    response_text text,
    response_sha text not null check(response_sha ~ '^[0-9a-f]{64}$'),
    response_bytes integer not null check(response_bytes>=0),
    capture_code text not null check(capture_code in ('CAPTURED','SENSITIVE','OVERSIZE','EMPTY')),
    replayable boolean not null,
    created_at timestamptz not null default now(),
    primary key(run_id,seq),
    foreign key(run_id,seq) references ai_engineering_step(run_id,seq) on delete restrict,
    check(not replayable or capture_code='CAPTURED'),
    check((capture_code='CAPTURED' and response_text is not null
       and response_bytes between 1 and 65536
       and response_bytes=octet_length(response_text)
       and response_sha=encode(sha256(convert_to(response_text,'UTF8')),'hex'))
       or (capture_code<>'CAPTURED' and response_text is null))
);
create function universal_scene_provider_evidence_admission() returns trigger language plpgsql as $$
begin
    if not exists(
        select 1 from ai_engineering_step s
        join ai_engineering_run r on r.id=s.run_id
        join ai_gateway_reservation b on b.id=s.call_id
        join ai_call_ledger l on l.id=s.call_id
        where s.run_id=new.run_id and s.seq=new.seq and s.call_id=new.call_id
          and s.state='STARTED' and s.role='universal_scene_edit'
          and r.state='RUNNING' and r.phase='UNIVERSAL_SCENE_EDIT'
          and not r.universal_recovery and r.used_calls=1
          and r.production_target is null and not r.publication_started
          and b.principal_id=r.actor_id and b.episode_id='ENGINEERING'
          and b.task_id='CONTROL_ENGINEERING' and b.provider='deepseek'
          and b.state='SETTLED' and b.held_micros between 0 and s.max_micros
          and l.agent_key='CONTROL_ENGINEERING' and l.operation='CONTROL_ENGINEERING_MODEL'
          and l.status='STARTED' and l.completed_at is null
          and l.model in ('deepseek-flash','deepseek-v4-pro')
          and s.max_micros<=r.max_micros and s.max_micros<=r.committed_micros
    ) then raise exception 'Missing scoped settled scene response' using errcode='23514'; end if;
    return new;
end
$$;
create trigger universal_scene_provider_evidence_insert before insert on universal_scene_provider_evidence
    for each row execute function universal_scene_provider_evidence_admission();
create trigger universal_scene_provider_evidence_immutable before update or delete on universal_scene_provider_evidence
    for each row execute function universal_scene_immutable();

-- A captured response is not itself a scene. This branch is evidence for a fresh
-- review-only recovery; the existing Java compiler, graph and renderer gates still apply.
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
  and (r.summary ~ '^Universal scene PATCH_VALIDATION rejected \[GRAPH_SCHEMA(/[A-Z0-9_]+)?\]; no source fallback or automatic retry\.$'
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
  and not exists(select 1 from universal_scene_version rejected where rejected.run_id=r.id)
union all
select r.id run_id,r.actor_id,g.source_revision_id,g.stream_id,g.selected_version,
       v.root_commit,d.base_commit::text base_commit,d.input_snapshot,r.instruction,
       v.graph_sha256,p.response_text patch,p.response_sha patch_sha
from ai_engineering_run r
join universal_scene_edit_grant g on g.run_id=r.id
join director_scene_revision d on d.id=g.source_revision_id and d.run_id=r.id and d.actor_id=r.actor_id
join production_preflight_audit a on a.id=d.audit_id and a.passed
join universal_scene_stream s on s.id=g.stream_id and s.actor_id=r.actor_id
join universal_scene_version v on v.stream_id=g.stream_id and v.id=g.selected_version
join universal_scene_provider_evidence p on p.run_id=r.id and p.seq=1 and p.replayable and p.capture_code='CAPTURED'
join ai_engineering_step step on step.run_id=r.id and step.seq=p.seq and step.call_id=p.call_id
  and step.role='universal_scene_edit' and step.state='UNCERTAIN' and step.result_json is null and step.result_sha is null
join ai_gateway_reservation b on b.id=p.call_id and b.principal_id=r.actor_id
  and b.episode_id='ENGINEERING' and b.task_id='CONTROL_ENGINEERING' and b.provider='deepseek'
  and b.state='SETTLED' and b.held_micros between 0 and step.max_micros
join ai_call_ledger l on l.id=p.call_id and l.status='FAILED' and l.failure_message='AUTONOMOUS_RESULT_NOT_CONFIRMED'
  and l.agent_key='CONTROL_ENGINEERING' and l.operation='CONTROL_ENGINEERING_MODEL'
  and l.model in ('deepseek-flash','deepseek-v4-pro') and l.completed_at is not null
  and l.input_tokens>0 and l.output_tokens>0 and l.total_tokens=l.input_tokens+l.output_tokens
where r.state='BLOCKED' and r.phase='UNIVERSAL_SCENE_EDIT'
  and r.summary ~ '^AI result not confirmed: JSON_VALIDATION \[[A-Z_]+\]\. Charge settled; response evidence retained; no new draft published\.$'
  and p.response_sha=encode(sha256(convert_to(p.response_text,'UTF8')),'hex')
  and step.max_micros<=r.max_micros and step.max_micros<=r.committed_micros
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
