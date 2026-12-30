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
    created_at timestamptz not null default now(),
    primary key(run_id,seq),
    foreign key(run_id,seq) references ai_engineering_step(run_id,seq) on delete restrict,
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
          and l.model in ('deepseek-flash','deepseek-v4-pro')
    ) then raise exception 'Missing scoped settled scene response' using errcode='23514'; end if;
    return new;
end
$$;
create trigger universal_scene_provider_evidence_insert before insert on universal_scene_provider_evidence
    for each row execute function universal_scene_provider_evidence_admission();
create trigger universal_scene_provider_evidence_immutable before update or delete on universal_scene_provider_evidence
    for each row execute function universal_scene_immutable();
