-- Isolated draft artifacts only. No production assets, scripts, renders or releases.
CREATE TABLE ai_gateway_tool_plan (
    parent_id uuid PRIMARY KEY REFERENCES ai_gateway_reservation(id),
    model text NOT NULL,
    max_charge_micros bigint NOT NULL CHECK (max_charge_micros>0),
    max_output_tokens integer NOT NULL CHECK (max_output_tokens BETWEEN 1 AND 9000),
    original_messages text NOT NULL CHECK (length(original_messages)<=100000),
    assistant_payload text NOT NULL CHECK (length(assistant_payload)<=400000),
    state text NOT NULL CHECK (state IN ('WAITING_TOOLS','READY','CLAIMED','COMPLETE','TERMINAL_UNCERTAIN')),
    expires_at timestamptz NOT NULL DEFAULT now()+interval '24 hours',
    continuation_call_id uuid UNIQUE,
    final_text text CHECK(length(final_text)<=100000)
);
CREATE TABLE ai_gateway_tool_result (
    parent_id uuid NOT NULL REFERENCES ai_gateway_tool_plan(parent_id),
    call_id text NOT NULL,
    approval_id uuid NOT NULL UNIQUE,
    result_text text NOT NULL CHECK(length(result_text)<=100000),
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY(parent_id,call_id)
);
CREATE TABLE ai_gateway_draft_artifact (
    parent_id uuid NOT NULL REFERENCES ai_gateway_tool_plan(parent_id),
    call_id text NOT NULL,
    title text NOT NULL CHECK(length(title) BETWEEN 1 AND 200),
    content text NOT NULL CHECK(length(content) BETWEEN 1 AND 40000),
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY(parent_id,call_id)
);
