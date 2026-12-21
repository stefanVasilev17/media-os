-- One explicit recovery after independently verified absence; preserves original audit and proposal.
CREATE TABLE ai_control_github_recovery (
 task_id uuid PRIMARY KEY REFERENCES ai_control_github_proposal(task_id),
 audit_id uuid NOT NULL UNIQUE REFERENCES ai_control_engineering_audit(id),
 created_at timestamptz NOT NULL DEFAULT now()
);
