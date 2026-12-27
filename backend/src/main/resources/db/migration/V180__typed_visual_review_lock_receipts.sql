-- Preserve the existing review-lock identity and every historical row.
-- The old single-table FK rejected valid Universal Scene render receipts.
-- Exactly one generated FK is non-null for each row; a caller cannot supply either key.
alter table director_scene_review_lock
    add column receipt_kind text not null default 'LEGACY'
        check (receipt_kind in ('LEGACY','UNIVERSAL')),
    add column legacy_receipt_id uuid generated always as
        (case when receipt_kind='LEGACY' then render_id else null::uuid end) stored,
    add column universal_receipt_id uuid generated always as
        (case when receipt_kind='UNIVERSAL' then render_id else null::uuid end) stored;

-- Atomically replace the single legacy FK with validated typed FKs. Existing rows
-- remain LEGACY and must still reference the exact director_scene_render row.
alter table director_scene_review_lock
    drop constraint director_scene_review_lock_render_id_fkey,
    add constraint director_scene_review_lock_render_id_fkey
        foreign key(legacy_receipt_id) references director_scene_render(render_id) on delete restrict,
    add constraint director_scene_review_lock_universal_receipt_fkey
        foreign key(universal_receipt_id) references universal_scene_render_receipt(render_id) on delete restrict;

-- Recheck the exact independently reviewed receipt and artifact at the write
-- boundary. The authenticated service separately verifies the private MP4 bytes.
-- An identical stored LOCK is allowed to be submitted again even after the
-- current-head admission view has closed. No other receipt may use this path.
create function director_scene_review_lock_receipt_guard() returns trigger language plpgsql as $$
begin
    if new.receipt_kind='UNIVERSAL' and not exists(
        select 1 from universal_scene_render_receipt q
        join universal_scene_version v on v.stream_id=q.stream_id and v.id=q.version_id
        join remotion_render r on r.id=q.render_id and r.input_props=q.manifest
        join ai_control_engineering_audit a on a.id=new.audit_id and a.actor_id=new.actor_id
        where q.render_id=new.render_id and q.actor_id=new.actor_id
          and v.source_revision_id=new.revision_id
          and r.status='SUCCEEDED' and r.profile='REVIEW' and r.media_type='video/mp4'
          and r.video_object_key is not null and r.video_object_bytes>0
          and r.video_sha256=new.artifact_sha256
          and (universal_scene_render_admitted(r.id,r.input_props,false)
            or exists(select 1 from director_scene_review_lock locked
                where locked.render_id=new.render_id and locked.revision_id=new.revision_id
                  and locked.actor_id=new.actor_id and locked.artifact_sha256=new.artifact_sha256
                  and locked.receipt_kind='UNIVERSAL'))
    ) then
        raise exception 'Exact reviewed universal render receipt required' using errcode='23514';
    end if;
    return new;
end
$$;
create trigger director_scene_review_lock_receipt_guard before insert on director_scene_review_lock
    for each row execute function director_scene_review_lock_receipt_guard();

-- Review locks are append-only for both receipt kinds, with the original
-- render/revision/audit uniqueness and all downstream admission queries intact.
create trigger director_scene_review_lock_immutable before update or delete on director_scene_review_lock
    for each row execute function universal_scene_immutable();
