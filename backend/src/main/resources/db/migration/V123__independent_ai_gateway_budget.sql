-- Independent AI foundation; deliberately no budget limits or provider enablement seeded.
CREATE TABLE ai_gateway_budget_lock (id integer PRIMARY KEY CHECK (id=1));
INSERT INTO ai_gateway_budget_lock VALUES (1);
CREATE TABLE ai_gateway_budget_limit (
    kind text NOT NULL CHECK (kind IN ('GLOBAL','PROVIDER','TASK')),
    scope_key text NOT NULL, limit_micros bigint NOT NULL CHECK (limit_micros>=0),
    PRIMARY KEY (kind,scope_key)
);
CREATE TABLE ai_gateway_reservation (
    id uuid PRIMARY KEY, principal_id text NOT NULL, episode_id text NOT NULL,
    task_id text NOT NULL, approval_id text NOT NULL, provider text NOT NULL,
    held_micros bigint NOT NULL CHECK (held_micros>=0),
    state text NOT NULL CHECK (state IN ('RESERVED','SETTLED','UNCERTAIN','RELEASED')),
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ai_gateway_one_use_approval ON ai_gateway_reservation(approval_id);
CREATE TABLE ai_gateway_reconciliation (
    reservation_id uuid PRIMARY KEY REFERENCES ai_gateway_reservation(id),
    evidence_id text NOT NULL UNIQUE,
    actor_id text NOT NULL,
    settled_micros bigint NOT NULL CHECK (settled_micros>=0),
    reconciled_at timestamptz NOT NULL DEFAULT now()
);
