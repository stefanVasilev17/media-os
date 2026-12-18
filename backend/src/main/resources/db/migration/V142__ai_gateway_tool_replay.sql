CREATE TABLE ai_gateway_tool_replay (
    parent_id uuid PRIMARY KEY REFERENCES ai_gateway_reservation(id),
    principal_id text NOT NULL,
    episode_id text NOT NULL,
    task_id text NOT NULL,
    payload text NOT NULL CHECK (length(payload) <= 1000000),
    created_at timestamptz NOT NULL DEFAULT now(),
    claimed_at timestamptz,
    replay_approval_id uuid UNIQUE,
    CHECK ((claimed_at IS NULL) = (replay_approval_id IS NULL))
);
