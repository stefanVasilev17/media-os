-- Metadata-only transactional outbox. Task state is the sole delivery state.
-- No credentials, private JSON payloads or media; no live dispatch is enabled.
create table agent_dispatch_intent (
    request_id uuid primary key references agent_task(request_id),
    input_repository varchar(256) not null check (input_repository ~ '^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$'),
    input_commit varchar(40) not null check (input_commit ~ '^[0-9a-f]{40}$'),
    input_path varchar(120) not null check (input_path ~ '^(requests|results)/[A-Za-z0-9_-]{1,100}[.]json$'),
    input_blob varchar(40) not null check (input_blob ~ '^[0-9a-f]{40}$'),
    public_repository varchar(256) not null check (public_repository ~ '^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$'),
    public_base_commit varchar(40) not null check (public_base_commit ~ '^[0-9a-f]{40}$'),
    check (lower(input_repository) <> lower(public_repository))
);

create function agent_dispatch_intent_immutable() returns trigger language plpgsql as $$
begin
    raise exception 'agent_dispatch_intent is immutable';
    return null;
end;
$$;
create trigger agent_dispatch_intent_no_mutation before update or delete or truncate on agent_dispatch_intent
    for each statement execute function agent_dispatch_intent_immutable();
