CREATE TABLE ai_control_engineering_audit (
    id uuid PRIMARY KEY, actor_id text NOT NULL, created_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE ai_control_task (
    id uuid PRIMARY KEY, actor_id text NOT NULL,
    episode_id uuid REFERENCES episode(id),
    domain text NOT NULL CHECK(domain IN ('PRODUCTION','ENGINEERING')),
    agent_key text NOT NULL, instruction text NOT NULL CHECK(length(instruction) BETWEEN 1 AND 12000),
    state text NOT NULL CHECK(state IN ('QUEUED','STARTED','WAITING_TOOLS','CONTINUING','COMPLETE','UNCERTAIN')),
    intake_audit_id uuid NOT NULL, workflow_id uuid UNIQUE,
    created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(),
    CHECK ((domain='PRODUCTION' AND episode_id IS NOT NULL) OR (domain='ENGINEERING' AND episode_id IS NULL))
);
CREATE INDEX ai_control_task_scope ON ai_control_task(actor_id,episode_id,agent_key,created_at DESC);
CREATE TABLE ai_control_message (
    id uuid PRIMARY KEY, task_id uuid NOT NULL REFERENCES ai_control_task(id),
    role text NOT NULL CHECK(role IN ('DIRECTOR','AGENT')),
    content text NOT NULL CHECK(length(content) BETWEEN 1 AND 100000),
    created_at timestamptz NOT NULL DEFAULT now()
);
