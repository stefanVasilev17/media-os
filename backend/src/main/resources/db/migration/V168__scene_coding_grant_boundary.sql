-- Do not treat stored layout-only consent as approval for multi-file source edits.
alter table ep0072_shot04_source_correction add column scene_coding_approved boolean not null default false;
update ai_engineering_run r
set state='CANCELLED', phase='SCENE_REAPPROVAL_REQUIRED',
    summary='Layout-only approval retired by the scene coding upgrade. Preview and approve a new visual revision.', updated_at=now()
where r.state='QUEUED' and exists (select 1 from ep0072_shot04_source_correction c where c.run_id=r.id);
