-- Metadata only. Admission and Director preflight are bound in the ledger transaction.
-- No new credentials, media, agent dispatch or activation is implied.
create table agent_dispatch_authorization (
    request_id uuid primary key references agent_dispatch_intent(request_id),
    preflight_audit_id uuid not null unique references production_preflight_audit(id),
    director_actor varchar(100) not null check (director_actor ~ '^[A-Za-z0-9_.:@-]{1,100}$'),
    authorized_at timestamptz not null,
    manifest_commit varchar(40) not null check (manifest_commit ~ '^[0-9a-f]{40}
);
create trigger agent_dispatch_authorization_no_mutation
    before update or delete or truncate on agent_dispatch_authorization
    for each statement execute function agent_dispatch_evidence_immutable();
),
    manifest_blob varchar(40) not null check (manifest_blob ~ '^[0-9a-f]{40}
);
create trigger agent_dispatch_authorization_no_mutation
    before update or delete or truncate on agent_dispatch_authorization
    for each statement execute function agent_dispatch_evidence_immutable();
),
    manifest_sha256 varchar(64) not null check (manifest_sha256 ~ '^[0-9a-f]{64}
);
create trigger agent_dispatch_authorization_no_mutation
    before update or delete or truncate on agent_dispatch_authorization
    for each statement execute function agent_dispatch_evidence_immutable();
)
);
create trigger agent_dispatch_authorization_no_mutation
    before update or delete or truncate on agent_dispatch_authorization
    for each statement execute function agent_dispatch_evidence_immutable();
