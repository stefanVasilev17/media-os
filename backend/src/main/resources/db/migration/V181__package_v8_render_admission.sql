-- Reviewed package graph uses the existing immutable universal receipt. No new queue.
create view universal_scene_package_reviewed_head as
select s.id stream_id,s.shot_id,s.actor_id,v.id version_id,v.run_id,v.source_revision_id,v.root_commit,
       v.input_snapshot,director_scene_current_snapshot(d) current_snapshot,
       o.voice_take_id,o.frames,o.historical_render_id,old.manifest historical_manifest,
       jsonb_build_object('universalVersionId',v.id,'universalStreamId',s.id,'universalReviewRunId',v.run_id,
          'universalGraphJson',v.graph_json,'universalGraphSha256',v.graph_sha256,
          'universalTimingJson',o.cues_json,'universalTimingSha256',o.cues_sha256,'universalCpuApproved',true,
          'universalPackagePlanJson',o.plan_json,'universalPackagePlanSha256',o.plan_sha256,
          'universalHistoricalRenderId',o.historical_render_id) graph_inputs
from universal_scene_stream s
join universal_scene_version v on v.stream_id=s.id and v.id=s.head_version
join universal_scene_package_origin o on o.stream_id=s.id and o.input_snapshot=v.input_snapshot
join director_scene_render old on old.render_id=o.historical_render_id
join director_scene_revision d on d.id=v.source_revision_id and d.run_id=v.run_id
  and d.actor_id=s.actor_id and d.shot_id=s.shot_id and d.input_snapshot=v.input_snapshot and d.root_commit::text=v.root_commit
join production_preflight_audit a on a.id=d.audit_id and a.passed
join ai_engineering_run r on r.id=v.run_id and r.actor_id=s.actor_id and r.state='READY'
  and r.phase='UNIVERSAL_SCENE_READY' and r.candidate_sha=v.graph_sha256 and r.reviewed_sha=v.graph_sha256
  and r.used_calls=2 and r.max_calls=3 and r.max_micros<=1000000 and not r.cancel_requested and not r.publication_started
join universal_scene_edit_grant g on g.run_id=r.id and g.source_revision_id=d.id
  and g.stream_id=s.id and g.selected_version=v.parent_version
where s.shot_id is not null and v.parent_version is not null and package_v8_prefix_preserved(s.shot_id)
  and v.input_snapshot=director_scene_current_snapshot(d)
  and v.graph_json::jsonb->>'frames'=o.frames::text
  and v.graph_json::jsonb->>'voiceSha256'=o.input_snapshot->>'audio'
  and exists(select 1 from jsonb_array_elements(v.graph_json::jsonb->'nodes') n where n->>'kind' in ('container','text','asset'))
  and not exists(select 1 from universal_scene_edit_grant pending join ai_engineering_run edit on edit.id=pending.run_id
      where pending.stream_id=s.id and edit.state in ('QUEUED','RUNNING','UNCERTAIN'))
  and not exists(select 1 from jsonb_array_elements(v.graph_json::jsonb->'nodes') n where n->>'kind'='asset'
      and not coalesce((
        (n->'asset'->>'id'='ATSemanticPill@legacy-v1' and n->'asset'->>'blobSha'='f815c849d1b77c7cbe609f74a15b8104e88a2ffe')
        or (n->'asset'->>'id'='ATPrimaryNode@legacy-v1' and n->'asset'->>'blobSha'='54203dca0680da3f80ccb10e9cf3868378192778')
        or (n->'asset'->>'id'='ep003-user-database@source-v1' and n->'asset'->>'blobSha'='a599dccc2a46a155db2bd839d86b1dac9444fdb4')
        or (n->'asset'->>'id' in ('enterprise-server@4','network-gateway@4','database@1','payment-card@1','payment-terminal@1','credential-vault@1') and n->'asset'->>'blobSha'='9ecc88a98954d9442e7cba3fcac25bb71624ec92')
      ),false))
  and exists(select 1 from ai_engineering_step x where x.run_id=r.id and x.seq=1 and x.role='universal_scene_edit'
      and x.state='COMPLETE' and x.result_sha=encode(sha256(convert_to(x.result_json,'UTF8')),'hex'))
  and exists(select 1 from ai_engineering_step x where x.run_id=r.id and x.seq=2 and x.role='review'
      and x.state='COMPLETE' and x.result_sha=encode(sha256(convert_to(x.result_json,'UTF8')),'hex')
      and x.result_json::jsonb->'approved'='true'::jsonb);

create function universal_scene_package_render_admitted(target uuid,props jsonb,allow_locked boolean)
returns boolean language sql stable as $$
    select exists(
      select 1 from universal_scene_render_receipt q
      join remotion_render r on r.id=q.render_id and r.input_props=q.manifest
      join universal_scene_package_reviewed_head h on h.stream_id=q.stream_id and h.version_id=q.version_id and h.actor_id=q.actor_id
      join episode_package_shot sh on sh.id=h.shot_id
      join episode_package_import p on p.id=sh.package_id and p.director_issuer=q.actor_issuer and p.director_subject=q.actor_subject
      where q.render_id=target and q.manifest=props
        and r.project_id='11111111-1111-1111-1111-111111111111'::uuid and r.episode_id is null
        and r.composition_id='EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL' and r.profile='REVIEW'
        and r.width=1920 and r.height=1080 and r.fps=30 and r.duration_in_frames=h.frames
        and props @> h.graph_inputs and not (props ? 'sourceRevisionId')
        and p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid and p.episode_key='EP0072' and sh.shot_key='SHOT04'
        and props->>'packageId'=p.id::text and props->>'episodeKey'=p.episode_key and props->>'shotKey'=sh.shot_key
        and props->>'expectedSourceCommit'=h.root_commit
        and props->>'voiceTakeId'=h.voice_take_id::text and props->>'audioSha256'=h.input_snapshot->>'audio'
        and props->>'scriptRevision'=h.input_snapshot->>'scriptRevision'
        and props->>'durationInFrames'=h.frames::text and props->'cueFrames'=h.historical_manifest->'cueFrames'
        and props->>'audioOffsetFrames'='54' and props->>'narrationSha256'=h.historical_manifest->>'narrationSha256'
        and props->>'sourceSha256'=h.historical_manifest->>'sourceSha256'
        and props->>'visualContract'='CHALLENGE-PROOF-V1'
        and props->>'previousRenderId'=h.historical_manifest->>'previousRenderId'
        and props->>'previousSourceCommit'=h.historical_manifest->>'previousSourceCommit'
        and props->>'previousVideoSha256'=h.historical_manifest->>'previousVideoSha256'
        and props->>'previousPngSha256'=h.historical_manifest->>'previousPngSha256'
        and props->>'previousFrameCount'='846' and props->>'previousLastEncodedFrame'='845'
        and props->>'directorCpuApproved'='true' and props->>'previewOnly'='false' and props->>'renderPurpose'='DIRECTOR_REVIEW'
        and exists(select 1 from production_preflight_audit audit where audit.id::text=props->>'preflightAuditId'
          and audit.passed and audit.action_key='POST__API_V1_EPISODE_PACKAGES_9DAC04AA_6177_4A24_8F82_3B76D9242C68_SHOTS_SHOT04_EP0072_RENDER')
        and (not exists(select 1 from director_scene_review_lock l join director_scene_revision sr on sr.id=l.revision_id where sr.shot_id=h.shot_id)
          or (allow_locked and r.status='SUCCEEDED' and exists(select 1 from director_scene_review_lock l
             where l.render_id=r.id and l.revision_id=h.source_revision_id and l.actor_id=h.actor_id and l.artifact_sha256=r.video_sha256)))
    )
$$;

create or replace function universal_scene_render_admitted(target uuid, props jsonb, allow_locked boolean)
returns boolean language sql stable as $$
    select exists(
      select 1 from universal_scene_render_receipt q
      join remotion_render r on r.id=q.render_id and r.input_props=q.manifest
      join universal_scene_reviewed_head h on h.stream_id=q.stream_id and h.version_id=q.version_id
        and h.actor_id=q.actor_id and h.native_episode_id=r.episode_id
      join episode e on e.id=r.episode_id
      where q.render_id=target and q.manifest=props
        and r.composition_id='AT-FACTORY-REVISION-SHOT' and r.engine_version='AT_FACTORY_REVISION_SHOT_V1'
        and r.width=1920 and r.height=1080 and r.fps=30 and r.duration_in_frames=h.frames
        and props @> h.graph_inputs
        and props->>'workspaceShotKey'=h.native_shot_key
        and props->>'shotKey'=replace(h.native_shot_key,' ','')
        and props->>'episodeKey'=e.episode_number
        and props->>'expectedSourceCommit'=h.root_commit
        and props->>'voiceTakeId'=h.voice_take_id::text and props->>'audioSha256'=h.voice_sha256
        and props->>'durationInFrames'=h.frames::text and props->'verifiedCues'=h.cues_json::jsonb
        and props->>'shotRevision'=h.input_snapshot->>'shotRevision'
        and props->>'scriptRevision'=h.input_snapshot->>'scriptRevision'
        and props->>'visualPlanRevision'=h.input_snapshot->>'sceneRevision'
        and exists(select 1 from episode_workspace_event w where w.episode_id=r.episode_id
          and w.event_type='REVISION_VIDEO_RENDER_QUEUED' and w.revision::text=props->>'shotRevision'
          and left(w.note,38)=r.id::text || ': ' and w.actor_issuer=q.actor_issuer and w.actor_subject=q.actor_subject)
        and (h.current_snapshot=h.input_snapshot or (allow_locked and r.status='SUCCEEDED'
          and h.current_snapshot - 'lock' - 'lockedArtifact'=h.input_snapshot - 'lock' - 'lockedArtifact'
          and exists(select 1 from episode_revision_video_lock l where l.episode_id=r.episode_id
            and l.shot_key=h.native_shot_key and l.render_id=r.id
            and l.artifact_sha256=r.video_sha256 and l.inputs=props)))
    ) or universal_scene_package_render_admitted(target,props,allow_locked)
$$;


create or replace function universal_scene_retire_stale_renders(target_project uuid) returns integer language plpgsql as $$
declare retired integer;
begin
    update remotion_render r set status='FAILED',progress=0,
        error=case when r.status='RUNNING' then 'Universal scene render interrupted. No automatic retry.'
            else 'Universal scene render inputs are no longer current. Fresh Director approval required.' end,
        finished_at=now(),updated_at=now()
    where r.project_id=target_project and r.composition_id in ('AT-FACTORY-REVISION-SHOT','EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL')
      and r.status in ('QUEUED','RUNNING')
      and universal_scene_render_required(r.id,r.input_props)
      and ((r.status='RUNNING' and r.updated_at<now()-interval '120 seconds')
        or (r.status='QUEUED' and not universal_scene_render_admitted(r.id,r.input_props,false)));
    get diagnostics retired=row_count;
    return retired;
end
$$;

create or replace function ep0072_shot04_revision_admitted(props jsonb) returns boolean language sql stable as $$
 select case
   when universal_scene_has_render_marker(props) then exists(select 1 from universal_scene_render_receipt q
        where q.manifest=props and universal_scene_package_render_admitted(q.render_id,props,false))
   when exists(select 1 from universal_scene_stream s join episode_package_shot sh on sh.id=s.shot_id
      where sh.package_id::text=props->>'packageId' and sh.shot_key='SHOT04' and s.head_version is not null) then false
   when props ? 'sourceRevisionId' then exists(
      select 1 from director_scene_render q where q.manifest=props and director_scene_render_admitted(q.render_id,props))
   else not exists(select 1 from episode_director_shot_lock l where l.package_id::text=props->>'packageId' and l.shot_key='SHOT04') end
$$;

-- Keep every existing lock row; expand the FK only to the same immutable receipt domain.
alter table director_scene_review_lock drop constraint director_scene_review_lock_render_id_fkey;
alter table director_scene_review_lock add constraint director_scene_review_lock_render_id_fkey foreign key(render_id) references remotion_render(id);
create function director_scene_review_lock_receipt_guard() returns trigger language plpgsql as $$
begin
 if tg_op<>'INSERT' then raise exception 'Visual review locks are immutable'; end if;
 if not exists(select 1 from director_scene_render q join remotion_render r on r.id=q.render_id
      where q.render_id=new.render_id and q.actor_id=new.actor_id and q.revision_id=new.revision_id
      and r.status='SUCCEEDED' and r.video_sha256=new.artifact_sha256)
    and not exists(select 1 from universal_scene_render_receipt q join universal_scene_version v on v.id=q.version_id
      join remotion_render r on r.id=q.render_id where q.render_id=new.render_id and q.actor_id=new.actor_id
      and v.source_revision_id=new.revision_id and r.status='SUCCEEDED' and r.video_sha256=new.artifact_sha256
      and universal_scene_package_render_admitted(r.id,r.input_props,true)) then
    raise exception 'Exact reviewed render receipt required';
 end if;
 return new;
end $$;
create trigger director_scene_review_lock_receipt_guard before insert or update or delete on director_scene_review_lock
 for each row execute function director_scene_review_lock_receipt_guard();
