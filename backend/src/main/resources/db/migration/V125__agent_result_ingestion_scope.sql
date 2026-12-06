-- Opt-in result scope, pinned when preparing the task. Existing intents have no scope.
alter table agent_dispatch_intent
    add column result_repository_id bigint check (result_repository_id > 0),
    add column result_base_commit varchar(40) check (result_base_commit ~ '^[0-9a-f]{40}$'),
    add check (num_nonnulls(result_repository_id, result_base_commit) in (0, 2));

-- Retain the first conflicting result for investigation without replacing accepted evidence.
create table agent_result_conflict (
    request_id uuid primary key references agent_task(request_id),
    result_commit varchar(40) not null check (result_commit ~ '^[0-9a-f]{40}$'),
    result_blob varchar(40) not null check (result_blob ~ '^[0-9a-f]{40}$'),
    result_sha256 varchar(64) not null check (result_sha256 ~ '^[0-9a-f]{64}$'),
    observed_at timestamptz not null,
    actor varchar(100) not null check (actor ~ '^[A-Za-z0-9_.:@-]{1,100}$')
);

create trigger agent_result_conflict_no_mutation before update or delete or truncate on agent_result_conflict
    for each statement execute function agent_dispatch_evidence_immutable();
