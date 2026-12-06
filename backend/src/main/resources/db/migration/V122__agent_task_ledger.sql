-- Additive, metadata-only pilot schema. No existing records or media modified.
-- Isolated candidate: do not deploy until the Java and PostgreSQL gates pass.
create table agent_task (
    request_id uuid primary key,
    batch_id uuid not null, -- correlation before a concept_batch exists; not a foreign key
    operation varchar(32) not null check (operation in ('GENERATE_CONCEPTS','REVIEW_CONCEPTS','REVISE_CONCEPTS','REEVALUATE_CONCEPTS')),
    attempt integer not null check (attempt = 1), -- no automatic retries in this pilot
    input_sha256 varchar(64) not null check (input_sha256 ~ '^[0-9a-f]{64}$'),
    knowledge_commit varchar(40) not null check (knowledge_commit ~ '^[0-9a-f]{40}$'),
    contract_commit varchar(40) not null check (contract_commit ~ '^[0-9a-f]{40}$'),
    pack_commit varchar(40) not null check (pack_commit ~ '^[0-9a-f]{40}$'),
    result_repository varchar(256) not null check (result_repository ~ '^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$'),
    result_branch varchar(200) not null check (result_branch ~ '^[A-Za-z0-9_-]+(/[A-Za-z0-9_-]+)*$'),
    result_path varchar(120) not null check (result_path ~ '^results/[A-Za-z0-9_-]{1,100}[.]json$'),
    deadline timestamptz not null,
    created_by varchar(100) not null check (created_by ~ '^[A-Za-z0-9_.:@-]{1,100}$'),
    status varchar(24) not null check (status in ('RECEIVED','PREFLIGHT_PASSED','DISPATCHING','DISPATCHED','UNKNOWN','RESULT_RECEIVED','CONTRACT_VALIDATED','BLOCKED','FAILED','CANCELLED')),
    version bigint not null check (version >= 0),
    fence bigint not null check (fence >= 0 and fence <= version),
    created_at timestamptz not null,
    updated_at timestamptz not null,
    lease_until timestamptz,
    failure varchar(32) check (failure in ('PREFLIGHT_DENIED','DISPATCH_UNCERTAIN','LEASE_EXPIRED','DEADLINE_EXPIRED','CONTRACT_INVALID','CONFLICT','CONFIRMED_NOT_DISPATCHED')),
    result_commit varchar(40) check (result_commit ~ '^[0-9a-f]{40}$'),
    result_blob varchar(40) check (result_blob ~ '^[0-9a-f]{40}$'),
    result_sha256 varchar(64) check (result_sha256 ~ '^[0-9a-f]{64}$'),
    unique (batch_id, operation),
    unique (result_repository,result_branch,result_path),
    check (deadline > created_at and updated_at >= created_at),
    check ((status = 'DISPATCHING') = (lease_until is not null)),
    check (lease_until is null or (lease_until > updated_at and lease_until <= deadline)),
    check (status not in ('DISPATCHING','DISPATCHED','UNKNOWN','RESULT_RECEIVED','CONTRACT_VALIDATED','FAILED') or fence > 0),
    check ((status in ('UNKNOWN','BLOCKED','FAILED')) = (failure is not null)),
    check (num_nonnulls(result_commit,result_blob,result_sha256) in (0,3)),
    check (status not in ('RESULT_RECEIVED','CONTRACT_VALIDATED') or result_commit is not null),
    check (result_commit is null or status in ('RESULT_RECEIVED','CONTRACT_VALIDATED','BLOCKED'))
);

create index agent_task_reconcile_idx on agent_task (status,deadline,lease_until)
    where status in ('DISPATCHING','DISPATCHED','UNKNOWN');

create table agent_task_audit (
    request_id uuid not null references agent_task(request_id),
    version bigint not null check (version >= 0),
    from_status varchar(24),
    to_status varchar(24) not null,
    fence bigint not null check (fence >= 0 and fence <= version),
    actor varchar(100) not null check (actor ~ '^[A-Za-z0-9_.:@-]{1,100}$'),
    occurred_at timestamptz not null,
    failure varchar(32),
    primary key (request_id,version),
    check ((version = 0 and from_status is null and to_status = 'RECEIVED') or (version > 0 and from_status is not null))
);

-- Append-only through normal SQL DML. Privileged DDL/role administration remains a separate trust boundary.
create function agent_task_audit_append_only() returns trigger language plpgsql as $$
begin
    raise exception 'agent_task_audit is append-only';
    return null;
end;
$$;
create trigger agent_task_audit_no_mutation before update or delete or truncate on agent_task_audit
    for each statement execute function agent_task_audit_append_only();
