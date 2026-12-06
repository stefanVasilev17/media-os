-- Immutable linkage from a reviewed agent batch to the existing Concept Studio draft.
-- Metadata only. No episode creation, production material or approval is changed.
create table concept_agent_import (
    concept_batch_id uuid primary key references concept_batch(id),
    agent_batch_id uuid not null unique,
    source_request_id uuid not null unique references agent_task(request_id),
    source_sha256 varchar(64) not null check (source_sha256 ~ '^[0-9a-f]{64}$'),
    qa_request_id uuid not null unique references agent_task(request_id),
    qa_sha256 varchar(64) not null check (qa_sha256 ~ '^[0-9a-f]{64}$'),
    director_actor varchar(100) not null,
    preflight_audit_id uuid not null unique references production_preflight_audit(id),
    created_at timestamptz not null default now(),
    check (source_request_id <> qa_request_id)
);
create trigger concept_agent_import_no_mutation before update or delete or truncate on concept_agent_import
    for each statement execute function agent_dispatch_evidence_immutable();
