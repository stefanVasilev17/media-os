-- Content-only universal scene history. Existing source revisions, releases, LOCKs and
-- render admission remain unchanged. No automatic migration of historical visuals.
create table universal_scene_stream (
    id uuid primary key,
    actor_id text not null,
    shot_id uuid references episode_package_shot(id) on delete restrict,
    native_episode_id uuid references episode(id) on delete restrict,
    native_shot_key varchar(40),
    head_version uuid,
    created_at timestamptz not null default now(),
    check ((shot_id is not null and native_episode_id is null and native_shot_key is null)
        or (shot_id is null and native_episode_id is not null and native_shot_key is not null
            and native_shot_key ~ '^SHOT [0-9]{2,3}$'))
);
create unique index universal_scene_package_stream on universal_scene_stream(shot_id) where shot_id is not null;
create unique index universal_scene_native_stream on universal_scene_stream(native_episode_id,native_shot_key) where native_episode_id is not null;

create table universal_scene_version (
    id uuid primary key,
    stream_id uuid not null references universal_scene_stream(id) on delete restrict,
    parent_version uuid,
    source_revision_id uuid not null references director_scene_revision(id) on delete restrict,
    run_id uuid unique references ai_engineering_run(id) on delete restrict,
    root_commit text not null check(root_commit ~ '^[a-f0-9]{40}$'),
    input_snapshot jsonb not null check(jsonb_typeof(input_snapshot)='object'),
    graph_json text not null check(octet_length(graph_json) between 2 and 1048576),
    graph_sha256 text not null check(graph_sha256 ~ '^[a-f0-9]{64}$'),
    created_at timestamptz not null default now(),
    unique(stream_id,id),
    foreign key(stream_id,parent_version) references universal_scene_version(stream_id,id) on delete restrict,
    check(parent_version is distinct from id),
    check((parent_version is null)=(run_id is null)),
    check(graph_sha256=encode(sha256(convert_to(graph_json,'UTF8')),'hex')),
    check(jsonb_typeof(graph_json::jsonb)='object'),
    check((graph_json::jsonb->>'version') is not distinct from id::text),
    check((graph_json::jsonb->>'shot') is not distinct from stream_id::text),
    check((graph_json::jsonb->>'parentVersion') is not distinct from parent_version::text),
    check((graph_json::jsonb->>'voiceSha256') is not distinct from (input_snapshot->>'audio')),
    check(input_snapshot->>'audio' is not null and input_snapshot->>'audio' ~ '^[a-f0-9]{64}$'),
    check(input_snapshot->>'lock' is null)
);
create unique index universal_scene_one_seed on universal_scene_version(stream_id) where parent_version is null;
alter table universal_scene_stream add constraint universal_scene_head_fk
    foreign key(id,head_version) references universal_scene_version(stream_id,id) on delete restrict;
create table universal_scene_object_identity (
    stream_id uuid not null,
    object_id text not null check(object_id ~ '^[A-Za-z][A-Za-z0-9_-]{0,63}$'),
    first_version uuid not null,
    primary key(stream_id,object_id),
    foreign key(stream_id,first_version) references universal_scene_version(stream_id,id) on delete restrict
);
create function universal_scene_immutable() returns trigger language plpgsql as $$
begin
    raise exception 'Immutable universal scene history' using errcode='23514';
end
$$;
create trigger universal_scene_version_immutable before update or delete on universal_scene_version
    for each row execute function universal_scene_immutable();
create trigger universal_scene_identity_immutable before update or delete on universal_scene_object_identity
    for each row execute function universal_scene_immutable();

-- Explicit graph-mode grant, bound to the exact selected immutable version
-- in the same transaction as the existing engineering authorization.
create table universal_scene_edit_grant (
    run_id uuid primary key references ai_engineering_run(id) on delete restrict,
    source_revision_id uuid not null unique references director_scene_revision(id) on delete restrict,
    stream_id uuid not null references universal_scene_stream(id) on delete restrict,
    selected_version uuid not null,
    foreign key(stream_id,selected_version) references universal_scene_version(stream_id,id) on delete restrict
);
create trigger universal_scene_edit_grant_immutable before update or delete on universal_scene_edit_grant
    for each row execute function universal_scene_immutable();

-- Exact approved PCM-derived cue manifest, immutable and bound to the initial stream.
create table universal_scene_timing (
    stream_id uuid primary key references universal_scene_stream(id) on delete restrict,
    voice_take_id uuid not null references episode_revision_voice_take(id) on delete restrict,
    voice_sha256 text not null check(voice_sha256 ~ '^[a-f0-9]{64}$'),
    frames integer not null check(frames between 2 and 108000),
    cues_json text not null check(octet_length(cues_json) between 2 and 32768),
    cues_sha256 text not null check(cues_sha256=encode(sha256(convert_to(cues_json,'UTF8')),'hex')),
    input_snapshot jsonb not null check(jsonb_typeof(input_snapshot)='object'),
    check(input_snapshot->>'audio' is not distinct from voice_sha256),
    check(input_snapshot->>'take' is not distinct from voice_take_id::text),
    check(jsonb_typeof(cues_json::jsonb)='array')
);
create trigger universal_scene_timing_immutable before update or delete on universal_scene_timing
    for each row execute function universal_scene_immutable();

-- The head is a forward-only pointer. A source-coding review cannot authorize a graph.
create function universal_scene_head_forward() returns trigger language plpgsql as $$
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
          and not exists(select 1 from episode_package_shot sh join episode_director_film f on f.package_id=sh.package_id where sh.id=d.shot_id)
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
        and r.used_calls=2 and not r.publication_started
        and exists(select 1 from universal_scene_edit_grant g where g.run_id=r.id
            and g.source_revision_id=v.source_revision_id and g.stream_id=v.stream_id and g.selected_version=v.parent_version)
        and exists(select 1 from ai_engineering_step a where a.run_id=r.id and a.seq=1
            and a.role='universal_scene_edit' and a.state='COMPLETE'
            and a.result_sha=encode(sha256(convert_to(a.result_json,'UTF8')),'hex'))
        and exists(select 1 from ai_engineering_step a where a.run_id=r.id and a.seq=2
            and a.role='review' and a.state='COMPLETE'
            and a.result_sha=encode(sha256(convert_to(a.result_json,'UTF8')),'hex')
            and a.result_json::jsonb->'approved'='true'::jsonb)
    ) then
        raise exception 'Exact independent graph review required' using errcode='23514';
    end if;
    return new;
end
$$;
create trigger universal_scene_head_forward before update on universal_scene_stream
    for each row execute function universal_scene_head_forward();
create trigger universal_scene_stream_immutable before delete on universal_scene_stream
    for each row execute function universal_scene_immutable();


-- Existing native revision render queue, with a separate immutable content receipt.
-- An old Worker heartbeat cannot advertise this new capability.
alter table episode_factory_worker_capability add column universal_scene_build_checked boolean not null default false;
create table universal_scene_render_receipt (
    render_id uuid primary key references remotion_render(id) on delete restrict,
    stream_id uuid not null,
    version_id uuid not null,
    actor_id text not null,
    actor_issuer text not null,
    actor_subject text not null,
    manifest jsonb not null check(jsonb_typeof(manifest)='object'),
    created_at timestamptz not null default now(),
    foreign key(stream_id,version_id) references universal_scene_version(stream_id,id) on delete restrict,
    check(manifest->>'universalVersionId' is not distinct from version_id::text),
    check(manifest->>'universalStreamId' is not distinct from stream_id::text),
    check(manifest->'universalCpuApproved' is not distinct from 'true'::jsonb)
);
create trigger universal_scene_render_receipt_immutable before update or delete on universal_scene_render_receipt
    for each row execute function universal_scene_immutable();

create view universal_scene_reviewed_head as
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
  and r.used_calls=2 and not r.cancel_requested and not r.publication_started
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
  and exists(select 1 from ai_engineering_step x where x.run_id=r.id and x.seq=1 and x.role='universal_scene_edit'
      and x.state='COMPLETE' and x.result_sha=encode(sha256(convert_to(x.result_json,'UTF8')),'hex'))
  and exists(select 1 from ai_engineering_step x where x.run_id=r.id and x.seq=2 and x.role='review'
      and x.state='COMPLETE' and x.result_sha=encode(sha256(convert_to(x.result_json,'UTF8')),'hex')
      and x.result_json::jsonb->'approved'='true'::jsonb);

create function universal_scene_has_render_marker(props jsonb) returns boolean language sql immutable as $$
    select exists(select 1 from jsonb_object_keys(case when jsonb_typeof(props)='object' then props else '{}'::jsonb end) k
      where left(k,9)='universal')
$$;

-- Removing graph fields from a previously bound render must not allow legacy fallback.
create function universal_scene_render_required(target uuid, props jsonb) returns boolean language sql stable as $$
    select universal_scene_has_render_marker(props)
      or exists(select 1 from universal_scene_render_receipt q where q.render_id=target)
$$;

-- Before claim, voice and completion, require current unlocked inputs. Historical
-- validation may recognize ONLY the already locked exact render and artifact.
create function universal_scene_render_admitted(target uuid, props jsonb, allow_locked boolean)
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
    )
$$;

-- Terminate stale graph jobs without reusing the Director's CPU consent.
-- Legacy jobs and every completed/locked render are outside this update.
create function universal_scene_retire_stale_renders(target_project uuid) returns integer language plpgsql as $$
declare retired integer;
begin
    update remotion_render r set status='FAILED',progress=0,
        error=case when r.status='RUNNING' then 'Universal scene render interrupted. No automatic retry.'
            else 'Universal scene render inputs are no longer current. Fresh Director approval required.' end,
        finished_at=now(),updated_at=now()
    where r.project_id=target_project and r.composition_id='AT-FACTORY-REVISION-SHOT'
      and r.status in ('QUEUED','RUNNING')
      and universal_scene_render_required(r.id,r.input_props)
      and ((r.status='RUNNING' and r.updated_at<now()-interval '120 seconds')
        or (r.status='QUEUED' and not universal_scene_render_admitted(r.id,r.input_props,false)));
    get diagnostics retired=row_count;
    return retired;
end
$$;
