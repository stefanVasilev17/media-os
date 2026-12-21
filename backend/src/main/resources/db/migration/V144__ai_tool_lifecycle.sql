ALTER TABLE ai_gateway_tool_plan ADD COLUMN redacted_at timestamptz;
ALTER TABLE ai_gateway_tool_replay ADD COLUMN redacted_at timestamptz;
CREATE TABLE ai_gateway_tool_recovery (
    parent_id uuid PRIMARY KEY REFERENCES ai_gateway_tool_plan(parent_id),
    continuation_call_id uuid NOT NULL UNIQUE,
    approval_id uuid NOT NULL UNIQUE,
    actor_id text NOT NULL,
    evidence_ref text NOT NULL CHECK(length(evidence_ref) BETWEEN 1 AND 160),
    prior_reservation_state text NOT NULL,
    held_micros bigint NOT NULL CHECK(held_micros>=0),
    closed_at timestamptz NOT NULL DEFAULT now()
);
