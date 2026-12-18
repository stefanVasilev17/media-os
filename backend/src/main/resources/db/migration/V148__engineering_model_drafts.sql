CREATE TABLE ai_control_engineering_result (
 task_id uuid PRIMARY KEY REFERENCES ai_control_task(id),
 call_id uuid UNIQUE NOT NULL,
 base_commit text NOT NULL CHECK(base_commit ~ '^[0-9a-f]{40}$'),
 result_json text NOT NULL CHECK(length(result_json) BETWEEN 1 AND 48000),
 result_sha text NOT NULL CHECK(result_sha ~ '^[0-9a-f]{64}$'),
 state text NOT NULL DEFAULT 'UNREVIEWED' CHECK(state IN ('UNREVIEWED','REVIEWED','REJECTED')),
 review_audit_id uuid REFERENCES ai_control_engineering_audit(id),
 created_at timestamptz NOT NULL DEFAULT now(),
 reviewed_at timestamptz
);
CREATE TABLE ai_control_dependency (
 task_id uuid NOT NULL REFERENCES ai_control_task(id),
 prerequisite_id uuid NOT NULL REFERENCES ai_control_task(id),
 PRIMARY KEY(task_id,prerequisite_id),
 CHECK(task_id<>prerequisite_id)
);
