-- Persist validated, data-only plans separately from model call history. No execution authority is added.
CREATE TABLE ai_engineering_plan (
    run_id uuid PRIMARY KEY REFERENCES ai_engineering_run(id),
    base_commit text NOT NULL CHECK(base_commit ~ '^[0-9a-f]{40}$'),
    instruction_sha text NOT NULL CHECK(instruction_sha ~ '^[0-9a-f]{64}$'),
    catalog_sha text NOT NULL CHECK(catalog_sha ~ '^[0-9a-f]{64}$'),
    plan_json text NOT NULL CHECK(length(plan_json) BETWEEN 1 AND 48000),
    plan_sha text NOT NULL CHECK(plan_sha ~ '^[0-9a-f]{64}$'),
    created_at timestamptz NOT NULL DEFAULT now()
);
