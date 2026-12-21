CREATE TABLE ai_control_package_result (
  task_id uuid PRIMARY KEY REFERENCES ai_control_task(id),
  call_id uuid NOT NULL UNIQUE REFERENCES ai_call_ledger(id),
  state text NOT NULL CHECK(state IN ('STARTED','COMPLETE','UNCERTAIN')),
  result_sha text CHECK(result_sha ~ '^[0-9a-f]{64}$'),
  created_at timestamptz NOT NULL DEFAULT now(),
  CHECK ((state='COMPLETE' AND result_sha IS NOT NULL) OR (state<>'COMPLETE' AND result_sha IS NULL))
);
