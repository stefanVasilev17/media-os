-- C2-A durable parent-plan metadata only. No scheduler, provider dispatch, gateway
-- reservation creation, child activation, or publication authority is added here.
-- Budget columns are consent-bound metadata; ai_gateway_reservation remains the
-- financial source of truth. Parent-owned runs remain non-claimable PARENT_PENDING.

ALTER TABLE ai_control_engineering_audit
    ADD CONSTRAINT ai_control_engineering_audit_id_actor_uq UNIQUE (id, actor_id);

CREATE TABLE ai_engineering_parent_plan (
    id uuid PRIMARY KEY,
    actor_id text NOT NULL CHECK (length(actor_id) BETWEEN 1 AND 200),
    audit_id uuid NOT NULL,
    approval_id uuid NOT NULL UNIQUE,
    request_sha text NOT NULL CHECK (request_sha ~ '^[0-9a-f]{64}$'),
    instruction text NOT NULL
        CHECK (char_length(instruction) BETWEEN 1 AND 48000
           AND octet_length(instruction) <= 192000),
    instruction_sha text NOT NULL CHECK (instruction_sha ~ '^[0-9a-f]{64}$'),
    base_commit text NOT NULL CHECK (base_commit ~ '^[0-9a-f]{40}$'),
    policy_json text NOT NULL
        CHECK (char_length(policy_json) BETWEEN 1 AND 48000
           AND octet_length(policy_json) <= 192000 AND policy_json IS JSON OBJECT),
    policy_sha text NOT NULL CHECK (policy_sha ~ '^[0-9a-f]{64}$'),
    plan_json text CHECK (plan_json IS NULL OR
        (char_length(plan_json) BETWEEN 1 AND 48000 AND octet_length(plan_json) <= 192000
         AND plan_json IS JSON OBJECT)),
    plan_sha text CHECK (plan_sha IS NULL OR plan_sha ~ '^[0-9a-f]{64}$'),
    catalog_sha text NOT NULL CHECK (catalog_sha ~ '^[0-9a-f]{64}$'),
    state text NOT NULL DEFAULT 'DRAFTING'
        CHECK (state IN ('DRAFTING','AWAITING_CONFIRMATION','QUEUED','RUNNING',
                         'BLOCKED','UNCERTAIN','CANCELLED','READY')),
    phase text NOT NULL DEFAULT 'DRAFTING'
        CHECK (length(phase) BETWEEN 1 AND 64),
    max_children smallint NOT NULL DEFAULT 6 CHECK (max_children BETWEEN 2 AND 6),
    child_call_limit smallint NOT NULL DEFAULT 8 CHECK (child_call_limit BETWEEN 3 AND 8),
    planning_review_calls smallint NOT NULL DEFAULT 2 CHECK (planning_review_calls BETWEEN 2 AND 6),
    max_calls integer NOT NULL DEFAULT 24 CHECK (max_calls BETWEEN 3 AND 24),
    used_calls integer NOT NULL DEFAULT 0 CHECK (used_calls >= 0 AND used_calls <= max_calls),
    -- Consent-bound parent envelope/counter projection; the gateway reservation ledger
    -- remains the sole financial source of truth for actual provider calls.
    max_micros bigint NOT NULL CHECK (max_micros BETWEEN 1 AND 12000000),
    committed_micros bigint NOT NULL DEFAULT 0
        CHECK (committed_micros >= 0 AND committed_micros <= max_micros),
    expires_at timestamptz NOT NULL,
    cancel_requested boolean NOT NULL DEFAULT false,
    candidate_json text CHECK (candidate_json IS NULL OR
        (char_length(candidate_json) <= 100000 AND octet_length(candidate_json) <= 400000
         AND candidate_json IS JSON OBJECT)),
    candidate_sha text CHECK (candidate_sha IS NULL OR candidate_sha ~ '^[0-9a-f]{64}$'),
    reviewed_sha text CHECK (reviewed_sha IS NULL OR reviewed_sha ~ '^[0-9a-f]{64}$'),
    pr_number integer CHECK (pr_number IS NULL OR pr_number > 0),
    commit_sha text CHECK (commit_sha IS NULL OR commit_sha ~ '^[0-9a-f]{40}$'),
    branch text CHECK (branch IS NULL OR length(branch) <= 255),
    summary text CHECK (summary IS NULL OR
        (char_length(summary) <= 12000 AND octet_length(summary) <= 48000)),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (id, actor_id),
    FOREIGN KEY (audit_id, actor_id)
        REFERENCES ai_control_engineering_audit(id, actor_id),
    CHECK (planning_review_calls <= max_calls),
    CHECK (max_children * 3 + planning_review_calls <= max_calls),
    CHECK ((plan_json IS NULL) = (plan_sha IS NULL))
);
CREATE INDEX ai_engineering_parent_plan_owner
    ON ai_engineering_parent_plan(actor_id, created_at DESC);
CREATE UNIQUE INDEX ai_engineering_parent_plan_single_running
    ON ai_engineering_parent_plan((1)) WHERE state='RUNNING';

CREATE TABLE ai_engineering_parent_child (
    parent_id uuid NOT NULL REFERENCES ai_engineering_parent_plan(id),
    package_key text NOT NULL CHECK (package_key ~ '^[a-z][a-z0-9-]{0,63}$'),
    ordinal smallint NOT NULL CHECK (ordinal BETWEEN 1 AND 5),
    child_run_id uuid NOT NULL UNIQUE,
    dependencies text NOT NULL DEFAULT '[]'
        CHECK (char_length(dependencies) <= 1000 AND octet_length(dependencies) <= 4000
           AND dependencies IS JSON ARRAY),
    allocated_calls smallint NOT NULL CHECK (allocated_calls BETWEEN 3 AND 8),
    allocated_micros bigint NOT NULL CHECK (allocated_micros BETWEEN 1 AND 12000000),
    role_path_sha text NOT NULL CHECK (role_path_sha ~ '^[0-9a-f]{64}$'),
    lineage_sha text CHECK (lineage_sha IS NULL OR lineage_sha ~ '^[0-9a-f]{64}$'),
    outcome text NOT NULL DEFAULT 'PENDING'
        CHECK (outcome IN ('PENDING','QUEUED','RUNNING','COMPLETE_FOR_PARENT',
                           'BLOCKED','UNCERTAIN','CANCELLED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (parent_id, package_key),
    UNIQUE (parent_id, ordinal),
    UNIQUE (child_run_id, parent_id, package_key)
);

-- Existing standalone workers claim QUEUED rows. Parent-owned runs cannot be QUEUED,
-- RUNNING, or READY until a later execution checkpoint explicitly authorizes that mode.
-- Deferred circular FKs require parent, child, and run identity to commit together.
ALTER TABLE ai_engineering_run
    ADD COLUMN parent_id uuid,
    ADD COLUMN package_key text;
ALTER TABLE ai_engineering_run
    DROP CONSTRAINT ai_engineering_run_state_check;
ALTER TABLE ai_engineering_run
    ADD CONSTRAINT ai_engineering_run_parent_state_ck CHECK (
        state IN ('QUEUED','RUNNING','READY','BLOCKED','UNCERTAIN','CANCELLED','PARENT_PENDING','COMPLETE_FOR_PARENT')
        AND (
            (parent_id IS NULL AND package_key IS NULL AND state NOT IN ('PARENT_PENDING','COMPLETE_FOR_PARENT'))
            OR
            (parent_id IS NOT NULL AND package_key IS NOT NULL
             AND state IN ('PARENT_PENDING','COMPLETE_FOR_PARENT','BLOCKED','UNCERTAIN','CANCELLED'))
        )
    );
ALTER TABLE ai_engineering_run
    ADD CONSTRAINT ai_engineering_run_parent_fk
        FOREIGN KEY (parent_id) REFERENCES ai_engineering_parent_plan(id),
    ADD CONSTRAINT ai_engineering_run_parent_owner_fk
        FOREIGN KEY (parent_id, actor_id)
        REFERENCES ai_engineering_parent_plan(id, actor_id),
    ADD CONSTRAINT ai_engineering_run_parent_package_ck CHECK (
        (parent_id IS NULL) = (package_key IS NULL)
        AND (package_key IS NULL OR package_key ~ '^[a-z][a-z0-9-]{0,63}$')
    ),
    ADD CONSTRAINT ai_engineering_run_parent_package_fk
        FOREIGN KEY (parent_id, package_key)
        REFERENCES ai_engineering_parent_child(parent_id, package_key)
        DEFERRABLE INITIALLY DEFERRED,
    ADD CONSTRAINT ai_engineering_run_parent_identity_uq
        UNIQUE (id, parent_id, package_key);
CREATE UNIQUE INDEX ai_engineering_run_parent_package_uq
    ON ai_engineering_run(parent_id, package_key) WHERE parent_id IS NOT NULL;
ALTER TABLE ai_engineering_parent_child
    ADD CONSTRAINT ai_engineering_parent_child_run_fk
        FOREIGN KEY (child_run_id, parent_id, package_key)
        REFERENCES ai_engineering_run(id, parent_id, package_key)
        DEFERRABLE INITIALLY DEFERRED;

-- Serialize aggregate call-count allocation against the parent envelope. Money is not
-- allocated here. The row lock is local metadata protection, not gateway accounting.
CREATE FUNCTION ai_engineering_parent_child_allocation_guard()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    parent_row ai_engineering_parent_plan%ROWTYPE;
    existing_count integer;
    existing_calls integer;
    existing_micros bigint;
BEGIN
    SELECT * INTO parent_row
      FROM ai_engineering_parent_plan
     WHERE id = COALESCE(NEW.parent_id, OLD.parent_id)
     FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'parent plan not found' USING ERRCODE='23503';
    END IF;
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'parent-child identity is immutable' USING ERRCODE='23514';
    END IF;
    IF TG_OP = 'UPDATE' AND
       (NEW.parent_id, NEW.package_key, NEW.ordinal, NEW.child_run_id,
        NEW.dependencies, NEW.allocated_calls, NEW.allocated_micros, NEW.role_path_sha)
       IS DISTINCT FROM
       (OLD.parent_id, OLD.package_key, OLD.ordinal, OLD.child_run_id,
        OLD.dependencies, OLD.allocated_calls, OLD.allocated_micros, OLD.role_path_sha) THEN
        RAISE EXCEPTION 'parent-child plan binding is immutable' USING ERRCODE='23514';
    END IF;
    SELECT count(*), COALESCE(sum(allocated_calls), 0), COALESCE(sum(allocated_micros), 0)
      INTO existing_count, existing_calls, existing_micros
      FROM ai_engineering_parent_child
     WHERE parent_id = NEW.parent_id
       AND (TG_OP <> 'UPDATE' OR (parent_id, package_key) <> (OLD.parent_id, OLD.package_key));
    IF existing_count + 1 > parent_row.max_children THEN
        RAISE EXCEPTION 'parent child count exceeds configured bound' USING ERRCODE='23514';
    END IF;
    IF parent_row.planning_review_calls + existing_calls + NEW.allocated_calls > parent_row.max_calls THEN
        RAISE EXCEPTION 'parent call allocation exceeds aggregate envelope' USING ERRCODE='23514';
    END IF;
    IF NEW.allocated_calls > parent_row.child_call_limit THEN
        RAISE EXCEPTION 'child call allocation exceeds per-child bound' USING ERRCODE='23514';
    END IF;
    IF existing_micros + NEW.allocated_micros > parent_row.max_micros THEN
        RAISE EXCEPTION 'parent child cost allocation exceeds aggregate envelope' USING ERRCODE='23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER ai_engineering_parent_child_allocation_guard_trg
    BEFORE INSERT OR UPDATE OR DELETE ON ai_engineering_parent_child
    FOR EACH ROW EXECUTE FUNCTION ai_engineering_parent_child_allocation_guard();

CREATE FUNCTION ai_engineering_parent_plan_binding_guard()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'parent plan identity is immutable' USING ERRCODE='23514';
    END IF;
    IF (NEW.id, NEW.actor_id, NEW.audit_id, NEW.approval_id, NEW.request_sha,
        NEW.instruction, NEW.instruction_sha, NEW.base_commit, NEW.policy_json,
        NEW.policy_sha, NEW.catalog_sha, NEW.max_children, NEW.child_call_limit,
        NEW.planning_review_calls, NEW.max_calls, NEW.expires_at)
       IS DISTINCT FROM
       (OLD.id, OLD.actor_id, OLD.audit_id, OLD.approval_id, OLD.request_sha,
        OLD.instruction, OLD.instruction_sha, OLD.base_commit, OLD.policy_json,
        OLD.policy_sha, OLD.catalog_sha, OLD.max_children, OLD.child_call_limit,
        OLD.planning_review_calls, OLD.max_calls, OLD.expires_at) THEN
        RAISE EXCEPTION 'parent authorization and envelope are immutable' USING ERRCODE='23514';
    END IF;
    IF OLD.plan_sha IS NOT NULL AND
       (NEW.plan_json, NEW.plan_sha) IS DISTINCT FROM (OLD.plan_json, OLD.plan_sha) THEN
        RAISE EXCEPTION 'confirmed parent plan binding is immutable' USING ERRCODE='23514';
    END IF;
    IF OLD.plan_sha IS NULL AND NEW.plan_sha IS NOT NULL AND NEW.state <> 'AWAITING_CONFIRMATION' THEN
        RAISE EXCEPTION 'parent plan may be bound only at awaiting confirmation' USING ERRCODE='23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER ai_engineering_parent_plan_binding_guard_trg
    BEFORE UPDATE OR DELETE ON ai_engineering_parent_plan
    FOR EACH ROW EXECUTE FUNCTION ai_engineering_parent_plan_binding_guard();

CREATE TABLE ai_engineering_parent_call (
    call_id uuid PRIMARY KEY REFERENCES ai_gateway_reservation(id),
    parent_id uuid NOT NULL REFERENCES ai_engineering_parent_plan(id),
    package_key text,
    child_run_id uuid,
    phase text NOT NULL CHECK (phase IN ('PLANNING','CHILD','REVIEW')),
    max_micros bigint NOT NULL CHECK (max_micros BETWEEN 1 AND 12000000),
    created_at timestamptz NOT NULL DEFAULT now(),
    CHECK ((package_key IS NULL) = (child_run_id IS NULL)),
    FOREIGN KEY (child_run_id, parent_id, package_key)
        REFERENCES ai_engineering_parent_child(child_run_id, parent_id, package_key)
        DEFERRABLE INITIALLY DEFERRED
);
CREATE UNIQUE INDEX ai_engineering_parent_call_parent_phase_uq
    ON ai_engineering_parent_call(parent_id, phase) WHERE package_key IS NULL;
CREATE UNIQUE INDEX ai_engineering_parent_call_child_phase_uq
    ON ai_engineering_parent_call(parent_id, package_key, phase) WHERE package_key IS NOT NULL;
