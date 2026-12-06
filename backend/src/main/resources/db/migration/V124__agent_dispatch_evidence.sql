-- Metadata-only candidate; not applied to production.
create table agent_dispatch_permit (
    request_id uuid primary key references agent_dispatch_intent(request_id),
    claim_version bigint not null check (claim_version > 0),
    fence bigint not null check (fence = claim_version),
    authorization_id uuid not null unique,
    actor varchar(100) not null check (actor ~ '^[A-Za-z0-9_.:@-]{1,100}$'),
    consumed_at timestamptz not null,
    foreign key (request_id,claim_version) references agent_task_audit(request_id,version)
);
create table agent_trigger_receipt (
    request_id uuid primary key references agent_dispatch_permit(request_id),
    public_repository varchar(256) not null check (public_repository ~ '^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$'),
    pull_number bigint not null check (pull_number > 0),
    head_commit varchar(40) not null check (head_commit ~ '^[0-9a-f]{40}$'),
    marker_blob varchar(40) not null check (marker_blob ~ '^[0-9a-f]{40}$'),
    verified_at timestamptz not null,
    unique (public_repository,pull_number)
);
create function agent_dispatch_evidence_immutable() returns trigger language plpgsql as $$
begin
    raise exception 'agent dispatch evidence is immutable';
    return null;
end;
$$;
create trigger agent_dispatch_permit_no_mutation before update or delete or truncate on agent_dispatch_permit
    for each statement execute function agent_dispatch_evidence_immutable();
create trigger agent_trigger_receipt_no_mutation before update or delete or truncate on agent_trigger_receipt
    for each statement execute function agent_dispatch_evidence_immutable();
