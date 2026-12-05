
-- Additive bounded text metadata only. No historical data changes.
create table concept_batch (
 id uuid primary key, project_id uuid not null references project(id),
 topic varchar(260) not null, source_origin varchar(24) not null check(source_origin in ('CHATGPT','MANUAL')),
 policy_version varchar(100) not null, revision integer not null check(revision between 1 and 20),
 created_by varchar(100) not null, created_at timestamptz not null default now()
);
create table concept_revision (
 id uuid primary key, batch_id uuid not null references concept_batch(id),
 batch_revision integer not null check(batch_revision between 1 and 20),
 concept_key varchar(20) not null check(concept_key in ('A','B','C')),
 payload jsonb not null check(jsonb_typeof(payload)='object' and octet_length(payload::text)<=48000),
 payload_hash char(64) not null, created_by varchar(100) not null,
 preflight_audit_id uuid not null references production_preflight_audit(id),
 created_at timestamptz not null default now(),
 unique(batch_id,batch_revision,concept_key), unique(batch_id,id)
);
create table concept_approval (
 id uuid primary key, batch_id uuid not null unique references concept_batch(id),
 concept_revision_id uuid not null, episode_id uuid not null unique references episode(id),
 director_actor varchar(100) not null, director_note text not null,
 preflight_audit_id uuid not null references production_preflight_audit(id),
 request_id uuid not null unique, request_hash char(64) not null,
 created_at timestamptz not null default now(),
 foreign key(batch_id,concept_revision_id) references concept_revision(batch_id,id)
);
create index concept_batch_project_created on concept_batch(project_id,created_at desc);
