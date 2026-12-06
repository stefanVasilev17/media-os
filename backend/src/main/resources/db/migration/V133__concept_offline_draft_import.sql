-- Separate unattested provenance; no agent_task, approval, or episode creation authority.
create table concept_offline_draft_import (
    draft_batch_id uuid primary key references concept_batch(id),
    source_batch_id uuid not null,
    packet_id uuid not null,
    source_revision integer not null check(source_revision between 1 and 20),
    request_id uuid not null unique,
    target_run uuid not null unique,
    revision_request uuid not null unique,
    qa_request uuid not null unique,
    identity_json jsonb not null check(jsonb_typeof(identity_json)='object' and octet_length(identity_json::text)<=4000),
    evidence jsonb not null check(jsonb_typeof(evidence)='object' and octet_length(evidence::text)<=450000),
    director_actor varchar(100) not null,
    preflight_audit_id uuid not null references production_preflight_audit(id),
    created_at timestamptz not null default now(),
    unique(source_batch_id,packet_id),
    foreign key(source_batch_id,packet_id) references concept_feedback_revision_packet(batch_id,id),
    check(draft_batch_id<>source_batch_id and revision_request<>qa_request)
);
create trigger concept_offline_draft_import_immutable before update or delete or truncate on concept_offline_draft_import
    for each statement execute function agent_dispatch_evidence_immutable();
