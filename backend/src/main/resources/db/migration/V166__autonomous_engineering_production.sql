-- Preserve all V155–V164 grants, receipts, and spend. Legacy grants cannot deploy production.
ALTER TABLE ai_engineering_run
 ADD COLUMN production_target text,
 ADD COLUMN correction_round integer NOT NULL DEFAULT 0 CHECK (correction_round BETWEEN 0 AND 3),
 DROP CONSTRAINT ai_engineering_run_max_calls_check,
 ADD CONSTRAINT ai_engineering_run_max_calls_check CHECK (max_calls BETWEEN 3 AND 10);
ALTER TABLE ai_engineering_step DROP CONSTRAINT ai_engineering_step_seq_check,
 ADD CONSTRAINT ai_engineering_step_seq_check CHECK (seq BETWEEN 1 AND 10);
UPDATE ai_engineering_run SET state='CANCELLED',phase='LEGACY_AUTHORIZATION_RETIRED',cancel_requested=true,updated_at=now()
 WHERE state='QUEUED';

CREATE TABLE ai_engineering_release (
 run_id uuid NOT NULL REFERENCES ai_engineering_run(id),
 round integer NOT NULL CHECK (round BETWEEN 0 AND 3),
 target text NOT NULL,
 commit_sha text NOT NULL CHECK (commit_sha ~ '^[0-9a-f]{40}$'),
 pr_number integer NOT NULL CHECK (pr_number>0),
 branch text NOT NULL CHECK (branch ~ '^mediaos/v54-run-[0-9a-f-]{36}(-r[1-3])?$'),
 candidate_json text NOT NULL CHECK (length(candidate_json)<=100000),
 state text NOT NULL DEFAULT 'AWAITING_APPROVAL' CHECK (state IN ('AWAITING_APPROVAL','APPROVED','DISPATCHING','PENDING','HEALTHY','BUILD_FAILED','DEPLOY_FAILED','UNCERTAIN','CANCELLED','EXPIRED','NOT_DISPATCHED')),
 audit_id uuid REFERENCES ai_control_engineering_audit(id),
 previous_deployment_id uuid,
 deployment_id uuid UNIQUE,
 diagnostics text CHECK (length(diagnostics)<=6000),
 checked_at timestamptz NOT NULL DEFAULT now(),
 dispatch_at timestamptz,
 PRIMARY KEY(run_id,round),
 UNIQUE(run_id,commit_sha),
 CHECK ((audit_id IS NULL)=(previous_deployment_id IS NULL)),
 CHECK (state NOT IN ('APPROVED','DISPATCHING','PENDING','HEALTHY','BUILD_FAILED','DEPLOY_FAILED','NOT_DISPATCHED','UNCERTAIN') OR audit_id IS NOT NULL),
 CHECK (state NOT IN ('PENDING','HEALTHY','BUILD_FAILED','DEPLOY_FAILED') OR deployment_id IS NOT NULL)
);
-- An unresolved dispatch (including an unconfirmed deployment) fences all newer production approvals.
CREATE UNIQUE INDEX ai_engineering_release_one_active ON ai_engineering_release((1))
 WHERE state IN ('APPROVED','DISPATCHING','PENDING','UNCERTAIN');
