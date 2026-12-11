-- Product Execution 04 SOURCE CANDIDATE. Not applied or authorized for rollout.
-- Independent visual history; preserve original package, voice and existing SHOT locks.
create table episode_package_scene_revision (
    request_id uuid primary key,
    package_id uuid not null,
    shot_key varchar(6) not null
        check (shot_key ~ '^SHOT(0[1-9]|[1-3][0-9]|40)$'),
    visual_revision integer not null check (visual_revision between 1 and 100),
    parent_request_id uuid,
    -- Derive the exact preceding ordinal, rather than trusting a supplied number.
    parent_visual_revision integer generated always as (
        case when visual_revision > 1 then visual_revision - 1 else null end
    ) stored,
    revision_sha256 char(64) not null
        check (revision_sha256 ~ '^[a-f0-9]{64}$'),
    payload_json text not null
        check (octet_length(payload_json) between 2 and 131072)
        check (jsonb_typeof(payload_json::jsonb) = 'object'),
    director_issuer text not null check (length(btrim(director_issuer)) > 0),
    director_subject text not null check (length(btrim(director_subject)) > 0),
    preflight_audit_id uuid not null unique references production_preflight_audit(id) on delete restrict,
    created_at timestamptz not null default now(),
    constraint ep_scene_rev_shot_fk foreign key (package_id, shot_key)
        references episode_package_shot (package_id, shot_key) on delete restrict,
    constraint ep_scene_rev_ordinal_uk unique (package_id, shot_key, visual_revision),
    constraint ep_scene_rev_digest_uk unique (package_id, shot_key, revision_sha256),
    constraint ep_scene_rev_parent_target_uk
        unique (package_id, shot_key, visual_revision, request_id),
    constraint ep_scene_rev_parent_presence_ck check (
        (visual_revision = 1 and parent_request_id is null)
        or (visual_revision > 1 and parent_request_id is not null)
    ),
    -- MATCH SIMPLE permits the first row's null parent. The presence check above
    -- requires all FK fields for subsequent rows. Parent must be the same SHOT
    -- and immediately preceding ordinal; no gaps, cross-package parents or cycles.
    constraint ep_scene_rev_parent_fk foreign key (
        package_id, shot_key, parent_visual_revision, parent_request_id
    ) references episode_package_scene_revision (
        package_id, shot_key, visual_revision, request_id
    ) on delete restrict
);

-- Secondary defense: a normal INSERT may only carry the stored package owner's
-- identity for the new package-first episode family. Authentication, audit binding,
-- render/voice/prototype proof, current lock checks and serialized admission remain
-- the responsibility of the actual service and must be integrated before enablement.
create function check_episode_package_scene_revision_owner()
returns trigger language plpgsql as $$
begin
    if not exists (
        select 1 from episode_package_import p
        where p.id = new.package_id
          and p.director_issuer = new.director_issuer
          and p.director_subject = new.director_subject
          and p.episode_key ~ '^EP(00[89]|0[1-9][0-9]|[1-9][0-9]{2,7})$'
          and p.episode_key <> 'EP900'
    ) then
        raise exception 'SCENE_REVISION_OWNER_OR_EPISODE_INVALID' using errcode = '23514';
    end if;
    return new;
end;
$$;

create trigger ep_scene_revision_owner_guard
before insert on episode_package_scene_revision
for each row execute function check_episode_package_scene_revision_owner();

-- Append-only history under ordinary SQL operations. Not protection against
-- privileged DDL or a database administrator disabling triggers.
create function reject_episode_package_scene_revision_mutation()
returns trigger language plpgsql as $$
begin
    raise exception 'SCENE_REVISION_APPEND_ONLY' using errcode = '55000';
    return null;
end;
$$;

create trigger ep_scene_revision_append_only
before update or delete or truncate on episode_package_scene_revision
for each statement execute function reject_episode_package_scene_revision_mutation();

-- Authenticated ScenePlan worker probe receipt, committed with the original MP4 metadata.
-- The assertion is not a Director approval or independent native build attestation.
create table episode_scene_plan_worker_receipt (
    render_id uuid primary key references remotion_render(id) on delete restrict,
    worker_id varchar(160) not null check (length(btrim(worker_id)) > 0),
    source_commit char(40) not null check (source_commit ~ '^[a-f0-9]{40}$'),
    plan_wire_sha256 char(64) not null check (plan_wire_sha256 ~ '^[a-f0-9]{64}$'),
    audio_sha256 char(64) not null check (audio_sha256 ~ '^[a-f0-9]{64}$'),
    video_sha256 char(64) not null check (video_sha256 ~ '^[a-f0-9]{64}$'),
    receipt_sha256 char(64) not null check (receipt_sha256 ~ '^[a-f0-9]{64}$'),
    payload_json text not null check (octet_length(payload_json) between 2 and 3072)
        check (jsonb_typeof(payload_json::jsonb) = 'object'),
    created_at timestamptz not null default now()
);
create trigger ep_scene_plan_worker_receipt_append_only
before update or delete or truncate on episode_scene_plan_worker_receipt
for each statement execute function reject_episode_package_scene_revision_mutation();

-- Admission snapshot is written in the SAME transaction as the queue row. No image bytes
-- are stored here: server records verification of the three uploaded PNGs at admission.
create table episode_scene_plan_admission_receipt (
    render_id uuid primary key references remotion_render(id) on delete restrict,
    package_id uuid not null,
    shot_key varchar(6) not null,
    request_id uuid not null unique,
    audit_id uuid not null unique references production_preflight_audit(id) on delete restrict,
    director_issuer text not null check(length(btrim(director_issuer))>0),
    director_subject text not null check(length(btrim(director_subject))>0),
    props_json text not null check(octet_length(props_json) between 2 and 131072)
        check(jsonb_typeof(props_json::jsonb)='object'),
    props_sha256 char(64) not null check(props_sha256 ~ '^[a-f0-9]{64}$'),
    created_at timestamptz not null default now(),
    foreign key(package_id,shot_key) references episode_package_shot(package_id,shot_key) on delete restrict
);
create trigger ep_scene_plan_admission_append_only
before update or delete or truncate on episode_scene_plan_admission_receipt
for each statement execute function reject_episode_package_scene_revision_mutation();

create table episode_scene_plan_lock_receipt (
    package_id uuid not null,
    shot_key varchar(6) not null,
    render_id uuid not null unique references episode_scene_plan_admission_receipt(render_id) on delete restrict,
    audit_id uuid not null unique references production_preflight_audit(id) on delete restrict,
    review_sha256 char(64) not null check(review_sha256 ~ '^[a-f0-9]{64}$'),
    predecessor_chain_sha256 char(64) not null check(predecessor_chain_sha256 ~ '^[a-f0-9]{64}$'),
    video_sha256 char(64) not null check(video_sha256 ~ '^[a-f0-9]{64}$'),
    director_issuer text not null,
    director_subject text not null,
    created_at timestamptz not null default now(),
    primary key(package_id,shot_key),
    foreign key(package_id,shot_key) references episode_director_shot_lock(package_id,shot_key) on delete restrict
);
create trigger ep_scene_plan_lock_receipt_append_only
before update or delete or truncate on episode_scene_plan_lock_receipt
for each statement execute function reject_episode_package_scene_revision_mutation();
