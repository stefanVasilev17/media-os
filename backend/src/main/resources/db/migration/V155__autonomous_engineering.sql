-- Additive, isolated engineering grants; no changes to existing episode or financial rows.
CREATE TABLE ai_engineering_run (
 id uuid PRIMARY KEY,
 actor_id text NOT NULL,
 audit_id uuid NOT NULL REFERENCES ai_control_engineering_audit(id),
 approval_id uuid NOT NULL UNIQUE,
 instruction text NOT NULL CHECK(length(instruction) BETWEEN 1 AND 12000),
 base_commit text NOT NULL CHECK(base_commit ~ '^[0-9a-f]{40}$'),
 max_calls integer NOT NULL CHECK(max_calls BETWEEN 3 AND 8),
 max_micros bigint NOT NULL CHECK(max_micros BETWEEN 1 AND 12000000),
 used_calls integer NOT NULL DEFAULT 0 CHECK(used_calls>=0 AND used_calls<=max_calls),
 committed_micros bigint NOT NULL DEFAULT 0 CHECK(committed_micros>=0 AND committed_micros<=max_micros),
 state text NOT NULL DEFAULT 'QUEUED' CHECK(state IN ('QUEUED','RUNNING','READY','BLOCKED','UNCERTAIN','CANCELLED')),
 phase text NOT NULL DEFAULT 'QUEUED',
 expires_at timestamptz NOT NULL,
 cancel_requested boolean NOT NULL DEFAULT false,
 candidate_json text CHECK(length(candidate_json)<=100000),
 candidate_sha text CHECK(candidate_sha ~ '^[0-9a-f]{64}$'),
 reviewed_sha text CHECK(reviewed_sha ~ '^[0-9a-f]{64}$'),
 summary text CHECK(length(summary)<=12000),
 publication_started boolean NOT NULL DEFAULT false,
 pr_number integer CHECK(pr_number>0),
 commit_sha text CHECK(commit_sha ~ '^[0-9a-f]{40}$'),
 branch text,
 created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ai_engineering_run_owner ON ai_engineering_run(actor_id,created_at DESC);
CREATE UNIQUE INDEX ai_engineering_run_single_worker ON ai_engineering_run((1)) WHERE state='RUNNING';
CREATE TABLE ai_engineering_step (
 run_id uuid NOT NULL REFERENCES ai_engineering_run(id),
 seq integer NOT NULL CHECK(seq BETWEEN 1 AND 8),
 role text NOT NULL,
 call_id uuid NOT NULL UNIQUE,
 max_micros bigint NOT NULL CHECK(max_micros>0),
 state text NOT NULL CHECK(state IN ('STARTED','COMPLETE','UNCERTAIN')),
 result_json text CHECK(length(result_json)<=48000),
 result_sha text CHECK(result_sha ~ '^[0-9a-f]{64}$'),
 created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now(),
 PRIMARY KEY(run_id,seq)
);
