-- "Generate all voices": one Director approval generates the missing voices of an episode in order.
-- It only creates Takes. A Take becomes the voice of a SHOT only through the Director's own approval.

create table voice_all_run(
    id uuid primary key,
    package_id uuid not null references episode_package_import(id) on delete restrict,
    request_id uuid not null unique,
    audit_id uuid not null unique references production_preflight_audit(id) on delete restrict,
    actor_issuer text not null, actor_subject text not null, actor_id text not null,
    maximum_characters integer not null check(maximum_characters between 20 and 60000),
    state text not null default 'RUNNING' check(state in ('RUNNING','STOPPED','FINISHED')),
    issue text check(length(issue)<=500),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);
create unique index voice_all_run_open on voice_all_run(package_id) where state='RUNNING';
create index voice_all_run_recent on voice_all_run(package_id,created_at desc);

create function voice_all_run_guard() returns trigger language plpgsql as $$
begin
    if tg_op='DELETE' then raise exception 'Voice approvals are permanent' using errcode='23514'; end if;
    if (old.id,old.package_id,old.request_id,old.audit_id,old.actor_issuer,old.actor_subject,old.actor_id,
        old.maximum_characters,old.created_at) is distinct from
       (new.id,new.package_id,new.request_id,new.audit_id,new.actor_issuer,new.actor_subject,new.actor_id,
        new.maximum_characters,new.created_at)
      or (old.state<>new.state and old.state<>'RUNNING')
    then raise exception 'A voice approval cannot be changed or reopened' using errcode='23514'; end if;
    return new;
end
$$;
create trigger voice_all_run_guard before update or delete on voice_all_run
for each row execute function voice_all_run_guard();

create function voice_all_run_verify() returns trigger language plpgsql as $$
begin
    if new.state<>'RUNNING' or not exists(
        select 1 from episode_package_import p join production_preflight_audit a on a.id=new.audit_id and a.passed
        where p.id=new.package_id and p.director_issuer=new.actor_issuer and p.director_subject=new.actor_subject
          and a.action_key=upper('POST__API_V1_EPISODE_PACKAGES_'||replace(p.id::text,'-','_')||'_VOICE_ALL'))
    then raise exception 'Exact audited Director approval required for the voices' using errcode='23514'; end if;
    return new;
end
$$;
create trigger voice_all_run_verify before insert on voice_all_run
for each row execute function voice_all_run_verify();

-- The exact approved texts. voice_request_id is fixed at approval, so one approval can pay for a SHOT at most once.
create table voice_all_shot(
    run_id uuid not null references voice_all_run(id) on delete restrict,
    shot_id uuid not null references episode_package_shot(id) on delete restrict,
    revision integer not null check(revision>0),
    narration_sha256 char(64) not null check(narration_sha256 ~ '^[a-f0-9]{64}$'),
    characters integer not null check(characters between 20 and 20000),
    voice_request_id uuid not null unique,
    primary key(run_id,shot_id)
);
create function voice_all_shot_guard() returns trigger language plpgsql as $$
begin
    if tg_op='INSERT' then
        if exists(select 1 from voice_all_run r join episode_package_shot s on s.id=new.shot_id and s.package_id=r.package_id
                  where r.id=new.run_id and r.state='RUNNING' and r.maximum_characters>=new.characters+
                      (select coalesce(sum(x.characters),0) from voice_all_shot x where x.run_id=new.run_id)) then return new; end if;
        raise exception 'The voice is outside the approved episode or number of characters' using errcode='23514';
    end if;
    raise exception 'The approved voice list is immutable' using errcode='23514';
end
$$;
create trigger voice_all_shot_guard before insert or update or delete on voice_all_shot
for each row execute function voice_all_shot_guard();

-- What the server measured in the sound itself. Advice for the Director, never an approval.
create table episode_package_voice_sound_check(
    take_id uuid primary key references episode_package_voice_take(id) on delete restrict,
    warnings text not null check(length(warnings)<=200),
    longest_pause_seconds numeric(8,2) not null,
    checked_at timestamptz not null default now()
);

-- REJECTED: the provider refused the request (HTTP 4xx), so no voice was made. Unlike UNCERTAIN it does not block a new approval.
alter table episode_package_voice_request drop constraint episode_package_voice_request_status_check;
alter table episode_package_voice_request add constraint episode_package_voice_request_status_check
    check(status in ('IN_FLIGHT','UNCERTAIN','COMPLETED','REJECTED'));
