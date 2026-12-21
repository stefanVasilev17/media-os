CREATE TABLE ai_control_delegation (
    parent_id uuid PRIMARY KEY REFERENCES ai_control_task(id),
    actor_id text NOT NULL,
    mode text NOT NULL CHECK(mode IN ('LOCAL_RULES','MODEL_RESULT')),
    proposal_hash text NOT NULL CHECK(proposal_hash ~ '^[0-9a-f]{64}$'),
    child_ids jsonb NOT NULL,
    audit_id uuid NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE ai_control_execution (
    id uuid PRIMARY KEY,
    task_id uuid NOT NULL UNIQUE REFERENCES ai_control_task(id),
    actor_id text NOT NULL,
    state text NOT NULL CHECK(state IN ('QUEUED','RUNNING','PASSED','FAILED','UNKNOWN')),
    lower_bound integer NOT NULL CHECK(lower_bound BETWEEN -10000 AND 10000),
    upper_bound integer NOT NULL CHECK(upper_bound BETWEEN -10000 AND 10000 AND upper_bound>lower_bound),
    base_sha text NOT NULL CHECK(base_sha ~ '^[0-9a-f]{64}$'),
    audit_id uuid NOT NULL,
    worker_id text, lease_id uuid, expires_at timestamptz,
    source_text text, source_sha text, test_output text,
    compile_exit integer, test_exit integer,
    created_at timestamptz NOT NULL DEFAULT now(), completed_at timestamptz,
    CHECK ((state='QUEUED' AND lease_id IS NULL AND worker_id IS NULL) OR state<>'QUEUED')
);

ALTER TABLE mediaos_worker_credential DROP CONSTRAINT mediaos_worker_credential_scope_check;
ALTER TABLE mediaos_worker_credential ADD CONSTRAINT mediaos_worker_credential_scope_check
 CHECK(scope IN ('RUNNER','SPLINE','SPLINE_SHOT','SPLINE_SNAPSHOT','REMOTION_CPU','REMOTION_GPU','SPLINE_GPU','VERIFICATION','CONTROL_CODE'));
