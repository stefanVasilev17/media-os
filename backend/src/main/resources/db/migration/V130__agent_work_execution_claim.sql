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

-- Defense in depth: the older receipt-backed result entry point must not bypass
-- the immutable execution-digest gate for new automatic requests.
create function agent_work_result_requires_authorization() returns trigger language plpgsql as $$
begin
    if old.result_commit is null and new.result_commit is not null
       and exists (select 1 from agent_dispatch_authorization a
                   where a.request_id=new.request_id and a.execution_required)
       and not exists (
           select 1 from agent_execution_claim e
           join agent_execution_result r using(request_id)
           join agent_trigger_receipt receipt on receipt.request_id=e.request_id and receipt.pull_number=e.pull_number
           where e.request_id=new.request_id and e.fence=new.fence and r.result_sha256=new.result_sha256
       ) then
        raise exception 'Work result requires its exact execution authorization';
    end if;
    return new;
end;
$$;
create trigger agent_work_result_authorization_guard before update on agent_task
    for each row execute function agent_work_result_requires_authorization();
