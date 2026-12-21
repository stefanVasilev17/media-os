-- Additive authority metadata only. Legacy allocation stays NULL: do not infer
-- authority from counters, child slices, reservations, usage or settled charges.
-- The existing gateway reservation ledger remains the actual financial source of truth.
ALTER TABLE ai_engineering_parent_plan
    ADD COLUMN parent_allocated_micros bigint;

ALTER TABLE ai_engineering_parent_plan
    ADD CONSTRAINT ai_engineering_parent_plan_parent_allocation_ck
    CHECK (parent_allocated_micros IS NULL OR
           (parent_allocated_micros >= 0 AND parent_allocated_micros <= max_micros));

-- Parent allocation is immutable authority metadata. In particular a legacy NULL
-- cannot be changed into an inferred executable allocation after row creation.
CREATE OR REPLACE FUNCTION ai_engineering_parent_plan_binding_guard()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'parent plan identity is immutable' USING ERRCODE='23514';
    END IF;
    IF (NEW.id, NEW.actor_id, NEW.audit_id, NEW.approval_id, NEW.request_sha,
        NEW.instruction, NEW.instruction_sha, NEW.base_commit, NEW.policy_json,
        NEW.policy_sha, NEW.catalog_sha, NEW.max_children, NEW.child_call_limit,
        NEW.planning_review_calls, NEW.max_calls, NEW.expires_at, NEW.parent_allocated_micros)
       IS DISTINCT FROM
       (OLD.id, OLD.actor_id, OLD.audit_id, OLD.approval_id, OLD.request_sha,
        OLD.instruction, OLD.instruction_sha, OLD.base_commit, OLD.policy_json,
        OLD.policy_sha, OLD.catalog_sha, OLD.max_children, OLD.child_call_limit,
        OLD.planning_review_calls, OLD.max_calls, OLD.expires_at, OLD.parent_allocated_micros) THEN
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

-- Extend V158's serialized aggregate allocation check so the parent slice and
-- all child slices remain disjoint and within the parent envelope. Locking the
-- parent row serializes concurrent child insert/update attempts.
CREATE OR REPLACE FUNCTION ai_engineering_parent_child_allocation_guard()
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
    IF COALESCE(parent_row.parent_allocated_micros, 0)
       + existing_micros + NEW.allocated_micros > parent_row.max_micros THEN
        RAISE EXCEPTION 'parent and child cost allocations exceed aggregate envelope' USING ERRCODE='23514';
    END IF;
    RETURN NEW;
END $$;
