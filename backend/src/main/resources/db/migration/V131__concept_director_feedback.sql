-- Director feedback is bounded metadata, not agent execution authority.
create table concept_director_feedback (
    batch_id uuid not null references concept_batch(id),
    id uuid not null,
    concept_revision_id uuid not null,
    revision_number integer not null check (revision_number between 1 and 20),
    concept_key varchar(20) not null check (concept_key in ('A','B','C')),
    concept_hash varchar(64) not null check (concept_hash ~ '^[0-9a-f]{64}$'),
    field_name varchar(80) not null,
    severity varchar(10) not null check (severity in ('BLOCKER','MAJOR','MINOR')),
    evidence varchar(2000) not null check (length(btrim(evidence)) >= 10),
    correction varchar(2000) not null check (length(btrim(correction)) >= 10),
    actor varchar(100) not null,
    audit_id uuid not null references production_preflight_audit(id),
    created_at timestamptz not null default now(),
    primary key(batch_id,id),
    foreign key(batch_id,concept_revision_id) references concept_revision(batch_id,id)
);
create table concept_director_feedback_review (
    batch_id uuid not null,
    id uuid not null,
    feedback_id uuid not null,
    concept_revision_id uuid not null,
    revision_number integer not null check (revision_number between 2 and 20),
    concept_hash varchar(64) not null check (concept_hash ~ '^[0-9a-f]{64}$'),
    outcome varchar(10) not null check (outcome in ('RESOLVED','PARTIAL','UNRESOLVED')),
    field_changed boolean not null,
    evidence varchar(2000) not null check (length(btrim(evidence)) >= 10),
    actor varchar(100) not null,
    audit_id uuid not null references production_preflight_audit(id),
    created_at timestamptz not null default now(),
    primary key(batch_id,id),
    unique(batch_id,feedback_id,concept_revision_id),
    foreign key(batch_id,feedback_id) references concept_director_feedback(batch_id,id),
    foreign key(batch_id,concept_revision_id) references concept_revision(batch_id,id),
    check (outcome <> 'RESOLVED' or field_changed)
);
create trigger concept_director_feedback_immutable before update or delete or truncate on concept_director_feedback
    for each statement execute function agent_dispatch_evidence_immutable();
create trigger concept_director_feedback_review_immutable before update or delete or truncate on concept_director_feedback_review
    for each statement execute function agent_dispatch_evidence_immutable();
