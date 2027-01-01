-- One place that answers "what is the finished film of this episode": films made through the shared
-- scene path live in episode_director_first_pass_film, older ones in episode_director_film.
create view episode_current_film as
select f.package_id,f.film_id,f.object_key,f.sha256::text sha256,f.byte_count,f.shot_count,f.render_ids,f.duration_in_frames
from episode_director_first_pass_film f where universal_first_pass_package(f.package_id)
union all
select f.package_id,f.film_id,f.object_key,f.sha256::text,f.byte_count,f.shot_count,f.render_ids,f.duration_in_frames
from episode_director_film f where not universal_first_pass_package(f.package_id);

-- Posts the Director approved for an exact time. Nothing is sent without such a row.
create table scheduled_post (
    id uuid primary key,
    package_id uuid not null references episode_package_import(id) on delete restrict,
    director_issuer text not null,
    director_subject text not null,
    platform varchar(16) not null check(platform in ('YOUTUBE_SHORT','DEV_ARTICLE')),
    source_id uuid not null,
    source_revision integer not null check(source_revision>0),
    -- Exactly what the Director read and approved. Sent as is.
    payload jsonb not null,
    publish_at timestamptz not null,
    state varchar(12) not null default 'SCHEDULED'
        check(state in ('SCHEDULED','SENDING','UPLOADED','PUBLISHED','CHECK','FAILED','CANCELLED')),
    attempts integer not null default 0 check(attempts>=0),
    next_attempt_at timestamptz not null,
    lease_until timestamptz,
    upload_session text,
    external_id varchar(64),
    external_url varchar(2048),
    issue varchar(500),
    audit_id uuid not null,
    actor varchar(256) not null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    check((state='SENDING')=(lease_until is not null)),
    check(state<>'UPLOADED' or external_id is not null),
    check(state<>'PUBLISHED' or external_url is not null)
);
-- The same Short or article can never be waiting, sending or live twice.
create unique index scheduled_post_once on scheduled_post(platform,source_id) where state not in ('FAILED','CANCELLED');
create index scheduled_post_due on scheduled_post(next_attempt_at) where state in ('SCHEDULED','SENDING','UPLOADED');

create table scheduled_post_event (
    id bigint generated always as identity primary key,
    post_id uuid not null references scheduled_post(id) on delete restrict,
    state varchar(12) not null,
    publish_at timestamptz not null,
    external_url varchar(2048),
    issue varchar(500),
    recorded_at timestamptz not null default now()
);
create function scheduled_post_guard() returns trigger language plpgsql as $$
begin
  if tg_op='DELETE' then raise exception 'Scheduled posts are kept as a record' using errcode='23514'; end if;
  if old.state in ('PUBLISHED','CANCELLED') then
    raise exception 'A published or cancelled post cannot change' using errcode='23514'; end if;
  if (new.id,new.package_id,new.platform,new.source_id,new.source_revision,new.payload,new.director_issuer,new.director_subject)
     is distinct from
     (old.id,old.package_id,old.platform,old.source_id,old.source_revision,old.payload,old.director_issuer,old.director_subject) then
    raise exception 'The approved content of a scheduled post cannot change' using errcode='23514'; end if;
  return new;
end
$$;
create trigger scheduled_post_guard before update or delete on scheduled_post
for each row execute function scheduled_post_guard();
create function scheduled_post_log() returns trigger language plpgsql as $$
begin
  if tg_op='INSERT' or (new.state,new.publish_at,new.issue) is distinct from (old.state,old.publish_at,old.issue) then
    insert into scheduled_post_event(post_id,state,publish_at,external_url,issue)
    values(new.id,new.state,new.publish_at,new.external_url,new.issue);
  end if;
  return null;
end
$$;
create trigger scheduled_post_log after insert or update on scheduled_post
for each row execute function scheduled_post_log();

-- YouTube channel connection. The token is stored encrypted; the key is only in the environment.
create table publishing_connection (
    director_issuer text not null,
    director_subject text not null,
    channel_id varchar(64) not null,
    channel_title varchar(200) not null,
    token_cipher text not null,
    issue varchar(500),
    connected_at timestamptz not null default now(),
    primary key(director_issuer,director_subject)
);
create table publishing_oauth_state (
    state_sha256 varchar(64) primary key check(state_sha256 ~ '^[a-f0-9]{64}$'),
    director_issuer text not null,
    director_subject text not null,
    verifier_cipher text not null,
    expires_at timestamptz not null
);
create table publishing_pause (
    director_issuer text not null,
    director_subject text not null,
    paused_at timestamptz not null default now(),
    primary key(director_issuer,director_subject)
);
