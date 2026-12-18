CREATE TABLE ai_control_github_proposal (
 task_id uuid PRIMARY KEY REFERENCES ai_control_task(id),
 actor_id text NOT NULL,
 audit_id uuid NOT NULL REFERENCES ai_control_engineering_audit(id),
 proposal_sha text NOT NULL CHECK(proposal_sha ~ '^[0-9a-f]{64}$'),
 base_commit text NOT NULL CHECK(base_commit ~ '^[0-9a-f]{40}$'),
 base_ref text NOT NULL,
 branch text NOT NULL UNIQUE,
 state text NOT NULL CHECK(state IN ('STARTED','COMMITTED','BRANCH_CREATED','PR_OPEN','UNKNOWN')),
 commit_sha text CHECK(commit_sha ~ '^[0-9a-f]{40}$'),
 pr_number integer CHECK(pr_number>0),
 created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE ai_control_github_feedback (
 id uuid PRIMARY KEY,
 task_id uuid NOT NULL REFERENCES ai_control_github_proposal(task_id),
 audit_id uuid NOT NULL REFERENCES ai_control_engineering_audit(id),
 commit_sha text NOT NULL CHECK(commit_sha ~ '^[0-9a-f]{40}$'),
 result_json text NOT NULL CHECK(length(result_json) <= 32000),
 created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ai_control_github_feedback_task ON ai_control_github_feedback(task_id, created_at DESC);
