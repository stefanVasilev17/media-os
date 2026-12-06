-- Default-off runtime; historical staged pilots keep their existing acceptance contract.
alter table agent_dispatch_authorization add column execution_required boolean not null default false;

-- Exactly one durable execution grant per authorized request. No lease recycling.
create table agent_execution_claim (
    request_id uuid primary key references agent_dispatch_authorization(request_id),
    execution_id uuid not null unique,
    credential_id uuid not null references mediaos_worker_credential(id),
    fence bigint not null check(fence>0),
    pull_number bigint not null check(pull_number>0),
    claimed_at timestamptz not null
);
create trigger agent_execution_claim_no_mutation before update or delete or truncate on agent_execution_claim
    for each statement execute function agent_dispatch_evidence_immutable();

-- Commit the digest of the one permissible private result before its external write.
create table agent_execution_result (
    request_id uuid primary key references agent_execution_claim(request_id),
    result_sha256 varchar(64) not null check(result_sha256 ~ '^[0-9a-f]{64}$'),
    authorized_at timestamptz not null
);
create trigger agent_execution_result_no_mutation before update or delete or truncate on agent_execution_result
    for each statement execute function agent_dispatch_evidence_immutable();
