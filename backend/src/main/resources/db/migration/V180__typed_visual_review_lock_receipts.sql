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


-- Canonical selection is a separate explicit Director action, never an automatic migration.
-- Retain the immutable historical origin and reviewed graph receipt after the current-head
-- admission closes on visual LOCK. No film or SHOT record is written by this migration.
create view ep0072_shot04_visual_lock_candidate as
select p.id package_id,s.id shot_id,q.actor_id,q.actor_issuer,q.actor_subject,r.id render_id,
       r.video_object_key,r.video_sha256,r.video_object_bytes,r.duration_in_frames,
       v.root_commit source_commit,t.id voice_take_id,t.revision script_revision,
       t.audio_object_key,t.audio_sha256,t.audio_size_bytes,t.duration_seconds,
       rev.narration,s.original_visual_story::text story,t.generated_alignment::text alignment,
       o.cue_frames
from universal_scene_render_receipt q
join universal_scene_version v on v.stream_id=q.stream_id and v.id=q.version_id
join universal_scene_package_origin o on o.stream_id=q.stream_id and o.input_snapshot=v.input_snapshot
join universal_scene_stream u on u.id=q.stream_id and u.head_version=v.id and u.actor_id=q.actor_id
join director_scene_revision d on d.id=v.source_revision_id and d.shot_id=u.shot_id
    and d.actor_id=q.actor_id and d.input_snapshot=v.input_snapshot and d.root_commit::text=v.root_commit
join director_scene_review_lock l on l.universal_receipt_id=q.render_id and l.render_id=q.render_id
    and l.revision_id=v.source_revision_id and l.actor_id=q.actor_id and l.receipt_kind='UNIVERSAL'
join remotion_render r on r.id=q.render_id and r.input_props=q.manifest and r.video_sha256=l.artifact_sha256
join episode_package_shot s on s.id=u.shot_id and s.shot_key='SHOT04'
join episode_package_import p on p.id=s.package_id and p.director_issuer=q.actor_issuer and p.director_subject=q.actor_subject
join episode_package_voice_take t on t.id=o.voice_take_id and t.shot_id=s.id and t.audio_sha256=o.voice_sha256
join episode_package_shot_revision rev on rev.shot_id=s.id and rev.revision=t.revision
where p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid and p.episode_key='EP0072'
  and p.source_sha256='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'
  and o.origin_render_id='18fb8b32-b538-40c9-bc83-fb8c79680129'::uuid
  and r.project_id='11111111-1111-1111-1111-111111111111'::uuid and r.episode_id is null
  and r.status='SUCCEEDED' and r.profile='REVIEW' and r.media_type='video/mp4'
  and r.composition_id='EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL'
  and r.width=1920 and r.height=1080 and r.fps=30 and r.duration_in_frames=o.frames
  and r.video_object_key='mediaos/media/video/v1/'||r.id::text||'.mp4'
  and r.video_object_bytes between 1024 and 268435456 and r.video_sha256 ~ '^[0-9a-f]{64}$'
  and r.input_props->>'packageId'=p.id::text and r.input_props->>'episodeKey'=p.episode_key
  and r.input_props->>'shotKey'=s.shot_key and r.input_props->>'sourceSha256'=p.source_sha256
  and r.input_props->>'voiceTakeId'=t.id::text and r.input_props->>'audioSha256'=t.audio_sha256
  and r.input_props->>'scriptRevision'=t.revision::text and r.input_props->'cueFrames'=o.cue_frames
  and r.input_props->>'durationInFrames'=o.frames::text
  and r.input_props->>'audioOffsetFrames'='54' and r.input_props->>'expectedSourceCommit'=v.root_commit
  and r.input_props->>'previousRenderId'='78328b4d-6d3f-48e9-8ea9-5dc4beb86500'
  and r.input_props->>'previousVideoSha256'='bf5b578ae084992b96b40009d56f75b600d9308857692be26d42c313ba29eecf'
  and r.input_props->>'previousPngSha256'='28672b36ef94dd31114814824351737888a5f314f8f1cf67564ecda048501239'
  and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
  and r.input_props->>'narrationSha256'='ac26a52d1c64429f04a5108a1d82930bd4d17c66ada4bc7f941a470ab38dc762'
  and t.storage_status='OBJECT_VERIFIED' and t.audio_size_bytes between 512 and 25165824
  and t.generated_alignment->>'mediaos_spoken_script_sha256'='ac26a52d1c64429f04a5108a1d82930bd4d17c66ada4bc7f941a470ab38dc762'
  and encode(sha256(convert_to(rev.narration,'UTF8')),'hex')='ac26a52d1c64429f04a5108a1d82930bd4d17c66ada4bc7f941a470ab38dc762'
  and exists(select 1 from episode_package_voice_choice c where c.shot_id=s.id and c.revision=t.revision and c.take_id=t.id)
  -- A visual LOCK alone cannot approve a later or changed script/voice. Once
  -- canonically locked, preserve the historical selection independently of edits.
  and (exists(select 1 from episode_director_shot_lock k
          where k.package_id=p.id and k.shot_key=s.shot_key and k.render_id=r.id)
       or (d.input_snapshot=director_scene_current_snapshot(d)
           and not exists(select 1 from episode_director_shot_lock k
               where k.package_id=p.id and k.shot_key=s.shot_key)))
  and universal_scene_package_render_admitted(r.id,r.input_props,true);
