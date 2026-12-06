-- Metadata only. Admission and Director preflight are bound in the ledger transaction.
-- No new credentials, media, agent dispatch or activation is implied.
create table agent_dispatch_authorization (
    request_id uuid primary key references agent_dispatch_intent(request_id),
    preflight_audit_id uuid not null unique references production_preflight_audit(id),
    director_actor varchar(100) not null check (director_actor ~ '^[A-Za-z0-9_.:@-]{1,100}$'),
    authorized_at timestamptz not null
);
create trigger agent_dispatch_authorization_no_mutation
    before update or delete or truncate on agent_dispatch_authorization
    for each statement execute function agent_dispatch_evidence_immutable();
