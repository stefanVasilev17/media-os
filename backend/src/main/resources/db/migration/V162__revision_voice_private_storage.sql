-- Keep historical bytes and approvals intact. New revision takes are private manifests only.
alter table episode_revision_voice_take
    alter column audio drop not null,
    add column storage_status varchar(20) not null default 'LEGACY_DB',
    add column audio_object_key text,
    add column audio_sha256 char(64),
    add column audio_size_bytes bigint,
    add column generation_request_id uuid references ep002_voice_generation_ledger(request_id);
alter table episode_revision_voice_take add constraint revision_voice_storage_ck check (
    (storage_status='LEGACY_DB' and audio is not null and audio_object_key is null
      and audio_sha256 is null and audio_size_bytes is null and generation_request_id is null)
    or (storage_status='OBJECT_VERIFIED' and audio is null
      and audio_object_key is not null
      and audio_object_key ~ '^mediaos/media/voice/v1/EP[0-9]{3,}/SHOT(0[1-9]|[1-3][0-9]|40)/[a-f0-9-]{36}/[a-f0-9-]{36}\.(mp3|wav)$'
      and audio_sha256 is not null and audio_sha256 ~ '^[a-f0-9]{64}$'
      and audio_size_bytes is not null and audio_size_bytes between 1 and 25165824
      and generation_request_id is not null)
);
create unique index revision_voice_object_key_uniq on episode_revision_voice_take(audio_object_key);
create unique index revision_voice_request_uniq on episode_revision_voice_take(generation_request_id);
create trigger revision_voice_no_new_binary before insert on episode_revision_voice_take
for each row execute function reject_new_episode_voice_bytea();
create function protect_revision_voice_storage() returns trigger language plpgsql as $$
begin
    if row(new.audio,new.storage_status,new.audio_object_key,new.audio_sha256,new.audio_size_bytes,new.generation_request_id)
       is distinct from row(old.audio,old.storage_status,old.audio_object_key,old.audio_sha256,old.audio_size_bytes,old.generation_request_id) then
         raise exception 'Revision voice storage manifest is immutable' using errcode='23514';
    end if;
    return new;
end;
$$;
create trigger revision_voice_no_storage_rewrite before update on episode_revision_voice_take
for each row execute function protect_revision_voice_storage();
