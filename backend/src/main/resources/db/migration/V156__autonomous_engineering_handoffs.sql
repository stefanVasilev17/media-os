-- Persist verified prerequisites and dependency edges for recoverable, auditable task orchestration.
ALTER TABLE ai_engineering_run
  ADD COLUMN worker_token uuid;

ALTER TABLE ai_engineering_step
  ADD COLUMN dependencies text NOT NULL DEFAULT '[]' CHECK(length(dependencies)<=1000),
  ADD COLUMN handoff text CHECK(length(handoff)<=3000),
  ADD COLUMN request_sha text CHECK(request_sha ~ '^[0-9a-f]{64}$');

-- A retry/restart may reuse a confirmed result for the identical bounded prompt,
-- but cannot create duplicate durable stages for the same run and request.
CREATE UNIQUE INDEX ai_engineering_step_request_once
  ON ai_engineering_step(run_id,request_sha) WHERE request_sha IS NOT NULL;
