-- Metadata only. Bind every revision to an exact locked vertical derivative.
create table episode_short_publishing_revision (
    reel_id uuid not null references episode_reel(id),
    vertical_sha256 varchar(64) not null check(vertical_sha256 ~ '^[a-f0-9]{64}$'),
    revision integer not null check(revision between 1 and 100),
    title varchar(100) not null check(length(btrim(title))>0),
    description text not null check(octet_length(description)<=18000),
    hashtags varchar(500) not null,
    priority integer check(priority between 1 and 1000),
    launch_day integer check(launch_day between 0 and 365),
    approved boolean not null default false,
    audit_id uuid not null,
    actor varchar(256) not null,
    recorded_at timestamptz not null default now(),
    primary key(reel_id,vertical_sha256,revision),
    check(not approved or (length(btrim(description))>0 and length(btrim(hashtags))>0 and priority is not null and launch_day is not null))
);
