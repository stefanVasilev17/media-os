-- Immutable metadata pointers only; source concept payloads remain in concept_revision.
create table concept_feedback_revision_packet (
    batch_id uuid not null references concept_batch(id),
    id uuid not null,
    source_revision integer not null check(source_revision between 1 and 20),
    feedback_ids jsonb not null check(jsonb_typeof(feedback_ids)='array' and jsonb_array_length(feedback_ids) between 1 and 10),
    packet_sha256 varchar(64) not null check(packet_sha256 ~ '^[0-9a-f]{64}$'),
    actor varchar(100) not null,
    audit_id uuid not null references production_preflight_audit(id),
    created_at timestamptz not null default now(),
    primary key(batch_id,id)
);
create table concept_feedback_revision_link (
    batch_id uuid not null,
    packet_id uuid not null,
    target_agent_batch uuid not null unique,
    evidence jsonb not null check(jsonb_typeof(evidence)='object' and octet_length(evidence::text)<=20000),
    actor varchar(100) not null,
    audit_id uuid not null references production_preflight_audit(id),
    created_at timestamptz not null default now(),
    primary key(batch_id,packet_id),
    foreign key(batch_id,packet_id) references concept_feedback_revision_packet(batch_id,id)
);
create trigger concept_feedback_revision_packet_immutable before update or delete or truncate on concept_feedback_revision_packet
    for each statement execute function agent_dispatch_evidence_immutable();
create trigger concept_feedback_revision_link_immutable before update or delete or truncate on concept_feedback_revision_link
    for each statement execute function agent_dispatch_evidence_immutable();
