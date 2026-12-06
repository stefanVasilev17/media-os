-- Separate immutable editorial decision. No episode/learning/execution grant.
create table concept_director_acceptance (
    draft_batch_id uuid primary key references concept_offline_draft_import(draft_batch_id),
    id uuid not null unique,
    request_id uuid not null unique,
    request_hash varchar(64) not null check(request_hash ~ '^[0-9a-f]{64}$'),
    concept_revision_id uuid not null,
    concept_hash varchar(64) not null check(concept_hash ~ '^[0-9a-f]{64}$'),
    context_hash varchar(64) not null check(context_hash ~ '^[0-9a-f]{64}$'),
    decision varchar(32) not null check(decision in ('ACCEPTED_STANDARD','ACCEPTED_WITH_OVERRIDE','REJECTED')),
    policy_version varchar(100) not null check(policy_version='mediaos.director-acceptance.v1.1'),
    decision_data jsonb not null check(jsonb_typeof(decision_data)='object' and octet_length(decision_data::text)<=350000),
    director_actor varchar(100) not null,
    preflight_audit_id uuid not null references production_preflight_audit(id),
    created_at timestamptz not null default now(),
    foreign key(draft_batch_id,concept_revision_id) references concept_revision(batch_id,id)
);
create trigger concept_director_acceptance_immutable before update or delete or truncate on concept_director_acceptance
    for each statement execute function agent_dispatch_evidence_immutable();
