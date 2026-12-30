-- Recovery is a fresh review-only grant. Never copy a provider step, reopen a failed
-- run, rewrite a graph, or reuse its authorization. Existing ordinary and legacy grants
-- retain their original admission rules.
alter table ai_engineering_run add column universal_recovery boolean not null default false;
alter table ai_engineering_run drop constraint ai_engineering_run_max_calls_check,
 add constraint ai_engineering_run_max_calls_check check (
   (not universal_recovery and (
   (recovery_source_run IS NULL AND recovery_source_commit IS NULL AND max_calls BETWEEN 3 AND 10)
   OR (recovery_source_run IS NOT NULL AND recovery_source_commit IS NOT NULL
       AND production_target IS NULL AND max_calls=1 AND max_micros=329492 AND correction_round=0
       AND ((recovery_source_run='ec8ea3b6-96a1-4ab3-96e6-daf27dc66c80'
             AND recovery_source_commit='e602699004c47edce04ac51ad5429a90e4048d2d')
           OR (recovery_source_run<>'ec8ea3b6-96a1-4ab3-96e6-daf27dc66c80' AND recovery_source_commit ~ '^[a-f0-9]{40}$')))
 ))
   or (universal_recovery and recovery_source_run is not null and recovery_source_run<>id
       and recovery_source_commit is not null and recovery_source_commit ~ '^[a-f0-9]{40}$'
       and production_target is null and max_calls=1 and correction_round=0
       and max_micros between 1 and 1417321)
 );

-- The two paid calls remain distinct financial operations, one in each run.
-- A completed step is not sufficient if its exact scoped reservation was not settled.
create view universal_scene_settled_step as
select p.run_id,p.seq,p.role,p.result_json,p.result_sha,p.max_micros,l.model,
       l.requested_output_token_limit as output_tokens
from ai_engineering_step p
join ai_engineering_run r on r.id=p.run_id
join ai_gateway_reservation b on b.id=p.call_id and b.principal_id=r.actor_id
  and b.episode_id='ENGINEERING' and b.task_id='CONTROL_ENGINEERING' and b.provider='deepseek'
  and b.state='SETTLED' and b.held_micros between 0 and p.max_micros
join ai_call_ledger l on l.id=p.call_id and l.status='SUCCEEDED'
  and l.agent_key='CONTROL_ENGINEERING' and l.operation='CONTROL_ENGINEERING_MODEL'
  and l.completed_at is not null
where p.state='COMPLETE' and p.result_json is not null
  and p.result_sha=encode(sha256(convert_to(p.result_json,'UTF8')),'hex')
  and p.max_micros<=r.max_micros and p.max_micros<=r.committed_micros;

-- Internal evidence only. No raw patch is returned by a Director endpoint.
create view universal_scene_saved_patch as
select r.id run_id,r.actor_id,g.source_revision_id,g.stream_id,g.selected_version,
       v.root_commit,d.base_commit::text base_commit,d.input_snapshot,r.instruction,
       v.graph_sha256,p.result_json patch,p.result_sha patch_sha
from ai_engineering_run r
join universal_scene_edit_grant g on g.run_id=r.id
join director_scene_revision d on d.id=g.source_revision_id and d.run_id=r.id and d.actor_id=r.actor_id
join production_preflight_audit a on a.id=d.audit_id and a.passed
join universal_scene_stream s on s.id=g.stream_id and s.actor_id=r.actor_id
join universal_scene_version v on v.stream_id=g.stream_id and v.id=g.selected_version
join universal_scene_settled_step p on p.run_id=r.id and p.seq=1 and p.role='universal_scene_edit'
where r.state='BLOCKED' and r.phase='UNIVERSAL_SCENE_EDIT'
  and r.summary ~ '^Universal scene PATCH_VALIDATION rejected \[GRAPH_SCHEMA(/[A-Z0-9_]+)?\]; no source fallback or automatic retry\.$'
  and r.max_calls=3 and r.used_calls=1 and r.production_target is null
  and not r.universal_recovery and r.recovery_source_run is null
  and not r.cancel_requested and not r.publication_started
  and r.candidate_json is null and r.candidate_sha is null and r.reviewed_sha is null
  and r.base_commit=d.base_commit::text and d.base_commit=d.root_commit
  and v.root_commit=d.root_commit::text and v.input_snapshot=d.input_snapshot
  and v.graph_sha256=encode(sha256(convert_to(v.graph_json,'UTF8')),'hex')
  and s.shot_id is not distinct from d.shot_id
  and s.native_episode_id is not distinct from d.native_episode_id
  and s.native_shot_key is not distinct from d.native_shot_key
  and not exists(select 1 from ai_engineering_step extra where extra.run_id=r.id and extra.seq<>1)
  and not exists(select 1 from universal_scene_version rejected where rejected.run_id=r.id);

create table universal_scene_recovery_grant (
    run_id uuid primary key references ai_engineering_run(id) on delete restrict,
    source_run uuid not null unique references ai_engineering_run(id) on delete restrict,
    stream_id uuid not null,
    selected_version uuid not null,
    original_graph_sha text not null check(original_graph_sha ~ '^[a-f0-9]{64}$'),
    patch_sha text not null check(patch_sha ~ '^[a-f0-9]{64}$'),
    candidate_sha text not null check(candidate_sha ~ '^[a-f0-9]{64}$'),
    review_prompt_sha text not null check(review_prompt_sha ~ '^[a-f0-9]{64}$'),
    model text not null check(model in ('deepseek-flash','deepseek-v4-pro')),
    output_tokens integer not null check(output_tokens between 1 and 24576),
    max_micros bigint not null check(max_micros=case model
        when 'deepseek-flash' then 300000+(1200000::bigint*output_tokens+999999)/1000000
        when 'deepseek-v4-pro' then 1320000+(3960000::bigint*output_tokens+999999)/1000000 end),
    foreign key(stream_id,selected_version) references universal_scene_version(stream_id,id) on delete restrict,
    check(run_id<>source_run)
);
create trigger universal_scene_recovery_grant_immutable before update or delete on universal_scene_recovery_grant
    for each row execute function universal_scene_immutable();

-- Require the original settled generation, the immutable exact recovered candidate,
-- and a separate settled, affirmative review in the fresh one-call run.
create function universal_scene_recovery_reviewed(target_run uuid,target_version uuid)
returns boolean language sql stable as $$
select exists(
    select 1 from ai_engineering_run r
    join universal_scene_recovery_grant q on q.run_id=r.id and q.source_run=r.recovery_source_run
    join universal_scene_saved_patch p on p.run_id=q.source_run and p.actor_id=r.actor_id
      and p.stream_id=q.stream_id and p.selected_version=q.selected_version
      and p.graph_sha256=q.original_graph_sha and p.patch_sha=q.patch_sha
    join universal_scene_version v on v.run_id=r.id and v.id=target_version
      and v.stream_id=q.stream_id and v.parent_version=q.selected_version
      and v.root_commit=p.root_commit and v.input_snapshot=p.input_snapshot
      and v.graph_sha256=q.candidate_sha
    join universal_scene_edit_grant g on g.run_id=r.id and g.source_revision_id=v.source_revision_id
      and g.stream_id=q.stream_id and g.selected_version=q.selected_version
    join director_scene_revision d on d.id=v.source_revision_id and d.run_id=r.id and d.actor_id=r.actor_id
      and d.root_commit::text=p.root_commit and d.base_commit::text=p.base_commit and d.input_snapshot=p.input_snapshot
    join director_scene_revision origin on origin.id=p.source_revision_id and origin.actor_id=r.actor_id
      and origin.audit_id=d.audit_id and origin.shot_id is not distinct from d.shot_id
      and origin.native_episode_id is not distinct from d.native_episode_id
      and origin.native_shot_key is not distinct from d.native_shot_key
    join universal_scene_settled_step review on review.run_id=r.id and review.seq=1 and review.role='review'
      and review.model=q.model and review.output_tokens=q.output_tokens and review.max_micros=q.max_micros
    where r.id=target_run and r.universal_recovery and r.max_calls=1 and r.used_calls=1
      and r.max_micros=q.max_micros and r.recovery_source_commit=p.base_commit and r.base_commit=p.base_commit
      and r.instruction=p.instruction and v.id=r.id
      and r.production_target is null and not r.cancel_requested and not r.publication_started
      and r.candidate_sha=q.candidate_sha and r.reviewed_sha=q.candidate_sha
      and review.result_json::jsonb->'approved'='true'::jsonb
      and jsonb_typeof(review.result_json::jsonb->'summary')='string'
      and length(trim(review.result_json::jsonb->>'summary')) between 1 and 8000
      and (review.result_json::jsonb - 'approved' - 'summary')='{}'::jsonb
      and not exists(select 1 from ai_engineering_step extra where extra.run_id=r.id and extra.seq<>1)
)
$$;

create or replace function universal_scene_head_forward() returns trigger language plpgsql as $$
declare v universal_scene_version%rowtype;
    parent_graph jsonb;
begin
    if row(new.id,new.actor_id,new.shot_id,new.native_episode_id,new.native_shot_key,new.created_at)
        is distinct from row(old.id,old.actor_id,old.shot_id,old.native_episode_id,old.native_shot_key,old.created_at)
        or new.head_version is null or new.head_version is not distinct from old.head_version then
        raise exception 'Invalid universal scene head mutation' using errcode='23514';
    end if;
    select * into v from universal_scene_version where stream_id=new.id and id=new.head_version;
    if not found or v.parent_version is distinct from old.head_version then
        raise exception 'Stale universal scene head' using errcode='23514';
    end if;
    -- Recheck the actual source and immutable timing at the promotion boundary.
    if not exists(
        select 1 from director_scene_revision d join production_preflight_audit a on a.id=d.audit_id and a.passed
        where d.id=v.source_revision_id and d.actor_id=new.actor_id
          and d.shot_id is not distinct from new.shot_id
          and d.native_episode_id is not distinct from new.native_episode_id
          and d.native_shot_key is not distinct from new.native_shot_key
          and d.root_commit::text=v.root_commit and d.input_snapshot=v.input_snapshot
          and d.input_snapshot=director_scene_current_snapshot(d)
          and d.input_snapshot->>'lock' is null and d.input_snapshot->>'take' is not null
          and (not exists(select 1 from episode_package_shot sh join episode_director_film f on f.package_id=sh.package_id where sh.id=d.shot_id) or universal_scene_package_predecessor_chain(d.shot_id) or universal_scene_package_first_pass_current(new.id))
          and not exists(select 1 from director_scene_review_lock l join director_scene_revision sr on sr.id=l.revision_id
              where sr.shot_id=d.shot_id or (sr.native_episode_id=d.native_episode_id and sr.native_shot_key=d.native_shot_key))
          and not exists(select 1 from director_scene_review_lock l join ep0072_shot04_source_revision er on er.id=l.revision_id
              where er.shot_id=d.shot_id)
    ) then
        raise exception 'Current unlocked source snapshot required' using errcode='23514';
    end if;
    if old.head_version is not null then
        select graph_json::jsonb into strict parent_graph from universal_scene_version
            where stream_id=new.id and id=old.head_version;
        if v.graph_json::jsonb->'frames' is distinct from parent_graph->'frames'
            or v.graph_json::jsonb->'cueIds' is distinct from parent_graph->'cueIds'
            or v.graph_json::jsonb->>'voiceSha256' is distinct from parent_graph->>'voiceSha256' then
            raise exception 'Protected scene timing changed' using errcode='23514';
        end if;
    end if;
    if v.run_id is not null and not exists(
        select 1 from ai_engineering_run r where r.id=v.run_id and r.actor_id=new.actor_id
        and r.state='RUNNING' and r.phase='UNIVERSAL_SCENE_REVIEWED'
        and r.candidate_sha=v.graph_sha256 and r.reviewed_sha=v.graph_sha256
        and not r.cancel_requested and r.expires_at>now()
        and not r.publication_started
        and exists(select 1 from universal_scene_edit_grant g where g.run_id=r.id
            and g.source_revision_id=v.source_revision_id and g.stream_id=v.stream_id and g.selected_version=v.parent_version)
        and ((not r.universal_recovery and r.used_calls=2
        and exists(select 1 from ai_engineering_step a where a.run_id=r.id and a.seq=1
            and a.role='universal_scene_edit' and a.state='COMPLETE'
            and a.result_sha=encode(sha256(convert_to(a.result_json,'UTF8')),'hex'))
        and exists(select 1 from ai_engineering_step a where a.run_id=r.id and a.seq=2
            and a.role='review' and a.state='COMPLETE'
            and a.result_sha=encode(sha256(convert_to(a.result_json,'UTF8')),'hex')
            and a.result_json::jsonb->'approved'='true'::jsonb)
        ) or universal_scene_recovery_reviewed(r.id,v.id))
    ) then
        raise exception 'Exact independent graph review required' using errcode='23514';
    end if;
    return new;
end
$$;

create or replace view universal_scene_reviewed_head as
select s.id as stream_id,s.native_episode_id,s.native_shot_key,s.actor_id,
       v.id as version_id,v.run_id,v.root_commit,v.input_snapshot,
       v.graph_json,v.graph_sha256,t.voice_take_id,t.voice_sha256,t.frames,t.cues_json,t.cues_sha256,
       director_scene_current_snapshot(d) as current_snapshot,
       jsonb_build_object('universalVersionId',v.id,'universalStreamId',s.id,'universalReviewRunId',v.run_id,
           'universalGraphJson',v.graph_json,'universalGraphSha256',v.graph_sha256,
           'universalTimingJson',t.cues_json,'universalTimingSha256',t.cues_sha256,'universalCpuApproved',true) as graph_inputs
from universal_scene_stream s
join universal_scene_version v on v.stream_id=s.id and v.id=s.head_version
join universal_scene_timing t on t.stream_id=s.id and t.input_snapshot=v.input_snapshot
join director_scene_revision d on d.id=v.source_revision_id and d.run_id=v.run_id
  and d.actor_id=s.actor_id and d.native_episode_id=s.native_episode_id and d.native_shot_key=s.native_shot_key
  and d.input_snapshot=v.input_snapshot and d.root_commit::text=v.root_commit
join production_preflight_audit a on a.id=d.audit_id and a.passed
join ai_engineering_run r on r.id=v.run_id and r.actor_id=s.actor_id and r.state='READY'
  and r.phase='UNIVERSAL_SCENE_READY' and r.candidate_sha=v.graph_sha256 and r.reviewed_sha=v.graph_sha256
  and ((not r.universal_recovery and r.used_calls=2) or r.universal_recovery) and not r.cancel_requested and not r.publication_started
join universal_scene_edit_grant g on g.run_id=r.id and g.source_revision_id=d.id
  and g.stream_id=s.id and g.selected_version=v.parent_version
where s.native_episode_id is not null and v.parent_version is not null
  and not exists(select 1 from universal_scene_edit_grant pending join ai_engineering_run edit on edit.id=pending.run_id
      where pending.stream_id=s.id and edit.state in ('QUEUED','RUNNING','UNCERTAIN'))
  and t.frames::text=v.graph_json::jsonb->>'frames'
  and t.voice_sha256=v.graph_json::jsonb->>'voiceSha256'
  and exists(select 1 from jsonb_array_elements(v.graph_json::jsonb->'nodes') n where n->>'kind' in ('container','text','asset'))
  and not exists(select 1 from jsonb_array_elements(v.graph_json::jsonb->'nodes') n where n->>'kind'='asset'
      and not coalesce((
        (n->'asset'->>'id'='ATSemanticPill@legacy-v1' and n->'asset'->>'blobSha'='f815c849d1b77c7cbe609f74a15b8104e88a2ffe')
        or (n->'asset'->>'id'='ATPrimaryNode@legacy-v1' and n->'asset'->>'blobSha'='54203dca0680da3f80ccb10e9cf3868378192778')
        or (n->'asset'->>'id'='ep003-user-database@source-v1' and n->'asset'->>'blobSha'='a599dccc2a46a155db2bd839d86b1dac9444fdb4')
        or (n->'asset'->>'id' in ('enterprise-server@4','network-gateway@4','database@1','payment-card@1','payment-terminal@1','credential-vault@1') and n->'asset'->>'blobSha'='9ecc88a98954d9442e7cba3fcac25bb71624ec92')
      ),false))
  and not exists(select 1 from director_scene_review_lock l join director_scene_revision sr on sr.id=l.revision_id
      where sr.native_episode_id=s.native_episode_id and sr.native_shot_key=s.native_shot_key)
  and ((not r.universal_recovery
  and exists(select 1 from ai_engineering_step x where x.run_id=r.id and x.seq=1 and x.role='universal_scene_edit'
      and x.state='COMPLETE' and x.result_sha=encode(sha256(convert_to(x.result_json,'UTF8')),'hex'))
  and exists(select 1 from ai_engineering_step x where x.run_id=r.id and x.seq=2 and x.role='review'
      and x.state='COMPLETE' and x.result_sha=encode(sha256(convert_to(x.result_json,'UTF8')),'hex')
      and x.result_json::jsonb->'approved'='true'::jsonb)
  ) or universal_scene_recovery_reviewed(r.id,v.id));

create or replace view universal_scene_package_reviewed_head as
select s.id stream_id,s.shot_id,s.actor_id,v.id version_id,v.source_revision_id,v.run_id,v.root_commit,
       v.input_snapshot,v.graph_json,v.graph_sha256,o.voice_take_id,o.voice_sha256,o.frames,o.cue_frames,
       o.origin_render_id,o.plan_json,o.plan_sha256,o.cues_json,o.cues_sha256,
       jsonb_build_object('universalVersionId',v.id,'universalStreamId',s.id,'universalReviewRunId',v.run_id,
           'universalGraphJson',v.graph_json,'universalGraphSha256',v.graph_sha256,
           'universalTimingJson',o.cues_json,'universalTimingSha256',o.cues_sha256,'universalCpuApproved',true,
           'universalPackageOriginRenderId',o.origin_render_id,'universalPackagePlanJson',o.plan_json,
           'universalPackagePlanSha256',o.plan_sha256) graph_inputs
from universal_scene_stream s
join universal_scene_version v on v.stream_id=s.id and v.id=s.head_version
join universal_scene_package_origin o on o.stream_id=s.id and o.input_snapshot=v.input_snapshot
join universal_scene_package_origin_candidate c on c.render_id=o.origin_render_id and c.release_id=o.origin_release_id
  and c.shot_id=s.shot_id and c.actor_id=s.actor_id and c.snapshot=o.input_snapshot
join director_scene_revision d on d.id=v.source_revision_id and d.run_id=v.run_id
  and d.actor_id=s.actor_id and d.shot_id=s.shot_id and d.input_snapshot=v.input_snapshot and d.root_commit::text=v.root_commit
join production_preflight_audit a on a.id=d.audit_id and a.passed
join ai_engineering_run r on r.id=v.run_id and r.actor_id=s.actor_id and r.state='READY'
  and r.phase='UNIVERSAL_SCENE_READY' and r.candidate_sha=v.graph_sha256 and r.reviewed_sha=v.graph_sha256
  and ((not r.universal_recovery and r.used_calls=2 and r.max_calls=3 and r.max_micros between 1 and 1000000) or r.universal_recovery)
  and not r.cancel_requested and not r.publication_started
join universal_scene_edit_grant g on g.run_id=r.id and g.source_revision_id=d.id and g.stream_id=s.id and g.selected_version=v.parent_version
where s.shot_id is not null and v.parent_version is not null
  and d.input_snapshot=director_scene_current_snapshot(d)
  and not exists(select 1 from universal_scene_edit_grant pending join ai_engineering_run edit on edit.id=pending.run_id
      where pending.stream_id=s.id and edit.state in ('QUEUED','RUNNING','UNCERTAIN'))
  and o.frames::text=v.graph_json::jsonb->>'frames' and o.voice_sha256=v.graph_json::jsonb->>'voiceSha256'
  and exists(select 1 from jsonb_array_elements(v.graph_json::jsonb->'nodes') n where n->>'kind' in ('container','text','asset'))
  and not exists(select 1 from jsonb_array_elements(v.graph_json::jsonb->'nodes') n where n->>'kind'='asset'
      and not coalesce((
        (n->'asset'->>'id'='ATSemanticPill@legacy-v1' and n->'asset'->>'blobSha'='f815c849d1b77c7cbe609f74a15b8104e88a2ffe')
        or (n->'asset'->>'id'='ATPrimaryNode@legacy-v1' and n->'asset'->>'blobSha'='54203dca0680da3f80ccb10e9cf3868378192778')
        or (n->'asset'->>'id'='ep003-user-database@source-v1' and n->'asset'->>'blobSha'='a599dccc2a46a155db2bd839d86b1dac9444fdb4')
        or (n->'asset'->>'id' in ('enterprise-server@4','network-gateway@4','database@1','payment-card@1','payment-terminal@1','credential-vault@1') and n->'asset'->>'blobSha'='9ecc88a98954d9442e7cba3fcac25bb71624ec92')
      ),false))
  and ((not r.universal_recovery
  and exists(select 1 from ai_engineering_step x where x.run_id=r.id and x.seq=1 and x.role='universal_scene_edit'
      and x.state='COMPLETE' and x.result_sha=encode(sha256(convert_to(x.result_json,'UTF8')),'hex'))
  and exists(select 1 from ai_engineering_step x where x.run_id=r.id and x.seq=2 and x.role='review'
      and x.state='COMPLETE' and x.result_sha=encode(sha256(convert_to(x.result_json,'UTF8')),'hex')
      and x.result_json::jsonb->'approved'='true'::jsonb)
  ) or universal_scene_recovery_reviewed(r.id,v.id));

create or replace view universal_scene_first_pass_reviewed_head as
select s.id stream_id,s.shot_id,s.actor_id,v.id version_id,v.source_revision_id,v.run_id,v.root_commit,
       o.frames,c.package_id,c.shot_key,c.director_issuer,c.director_subject,
       jsonb_build_object('universalVersionId',v.id,'universalStreamId',s.id,'universalReviewRunId',v.run_id,
           'universalGraphJson',v.graph_json,'universalGraphSha256',v.graph_sha256,
           'universalTimingJson',o.cues_json,'universalTimingSha256',o.cues_sha256,'universalCpuApproved',true,
           'packageFirstPass',true,'packageId',c.package_id,'episodeKey',c.episode_key,'shotKey',c.shot_key,
           'workspaceShotKey','SHOT '||substring(c.shot_key from 5),'sourceSha256',c.input_manifest->>'sourceSha256',
           'narrationSha256',c.input_manifest->>'narrationSha256','scriptRevision',c.revision,
           'voiceTakeId',o.voice_take_id,'audioSha256',o.voice_sha256,'voiceBytes',c.audio_size_bytes,
           'durationInFrames',o.frames,'audioFrames',o.frames-o.audio_offset_frames,'audioOffsetFrames',o.audio_offset_frames,
           'expectedSourceCommit',v.root_commit,'directorCpuApproved',true,'previewOnly',false,
           'nativeBeats','[]'::jsonb,'verifiedCues',o.cues_json::jsonb)
           || case when c.previous_render_id is null then '{}'::jsonb else
             jsonb_build_object('previousRenderId',c.previous_render_id,'previousVideoSha256',c.previous_sha256,
                 'previousVideoBytes',c.previous_bytes,'previousFrameCount',c.previous_frames,
                 'previousLastEncodedFrame',c.previous_frames-1) end graph_inputs
from universal_scene_stream s
join universal_scene_version v on v.stream_id=s.id and v.id=s.head_version
join universal_scene_package_first_pass_origin o on o.stream_id=s.id and o.input_snapshot=v.input_snapshot
join universal_scene_package_first_pass_inputs c on c.shot_id=s.shot_id and c.actor_id=s.actor_id
join director_scene_revision d on d.id=v.source_revision_id and d.run_id=v.run_id
  and d.actor_id=s.actor_id and d.shot_id=s.shot_id and d.input_snapshot=v.input_snapshot and d.root_commit::text=v.root_commit
join production_preflight_audit a on a.id=d.audit_id and a.passed
join ai_engineering_run r on r.id=v.run_id and r.actor_id=s.actor_id and r.state='READY'
  and r.phase='UNIVERSAL_SCENE_READY' and r.candidate_sha=v.graph_sha256 and r.reviewed_sha=v.graph_sha256
  and ((not r.universal_recovery and r.used_calls=2 and r.max_calls=3 and r.max_micros between 1 and 1000000) or r.universal_recovery)
  and not r.cancel_requested and not r.publication_started
join universal_scene_edit_grant g on g.run_id=r.id and g.source_revision_id=d.id and g.stream_id=s.id and g.selected_version=v.parent_version
where s.shot_id is not null and v.parent_version is not null
  and universal_scene_package_first_pass_current(s.id)
  and not exists(select 1 from director_scene_review_lock l join director_scene_revision x on x.id=l.revision_id where x.shot_id=s.shot_id)
  and d.input_snapshot=director_scene_current_snapshot(d)
  and not exists(select 1 from universal_scene_edit_grant pending join ai_engineering_run edit on edit.id=pending.run_id
      where pending.stream_id=s.id and edit.state in ('QUEUED','RUNNING','UNCERTAIN'))
  and o.frames::text=v.graph_json::jsonb->>'frames' and o.voice_sha256=v.graph_json::jsonb->>'voiceSha256'
  and exists(select 1 from jsonb_array_elements(v.graph_json::jsonb->'nodes') n where n->>'kind' in ('container','text','asset'))
  and not exists(select 1 from jsonb_array_elements(v.graph_json::jsonb->'nodes') n where n->>'kind'='asset'
      and not coalesce((
        (n->'asset'->>'id'='ATSemanticPill@legacy-v1' and n->'asset'->>'blobSha'='f815c849d1b77c7cbe609f74a15b8104e88a2ffe')
        or (n->'asset'->>'id'='ATPrimaryNode@legacy-v1' and n->'asset'->>'blobSha'='54203dca0680da3f80ccb10e9cf3868378192778')
        or (n->'asset'->>'id'='ep003-user-database@source-v1' and n->'asset'->>'blobSha'='a599dccc2a46a155db2bd839d86b1dac9444fdb4')
        or (n->'asset'->>'id' in ('enterprise-server@4','network-gateway@4','database@1','payment-card@1','payment-terminal@1','credential-vault@1') and n->'asset'->>'blobSha'='9ecc88a98954d9442e7cba3fcac25bb71624ec92')
      ),false))
  and ((not r.universal_recovery
  and exists(select 1 from ai_engineering_step x where x.run_id=r.id and x.seq=1 and x.role='universal_scene_edit'
      and x.state='COMPLETE' and x.result_sha=encode(sha256(convert_to(x.result_json,'UTF8')),'hex'))
  and exists(select 1 from ai_engineering_step x where x.run_id=r.id and x.seq=2 and x.role='review'
      and x.state='COMPLETE' and x.result_sha=encode(sha256(convert_to(x.result_json,'UTF8')),'hex')
      and x.result_json::jsonb->'approved'='true'::jsonb)
  ) or universal_scene_recovery_reviewed(r.id,v.id));
