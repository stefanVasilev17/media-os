CREATE TABLE ai_control_knowledge (
 id uuid PRIMARY KEY,
 source_task_id uuid NOT NULL REFERENCES ai_control_task(id),
 actor_id text NOT NULL,
 domain text NOT NULL CHECK(domain IN ('PRODUCTION','ENGINEERING')),
 agent_key text NOT NULL,
 note text NOT NULL CHECK(length(note) BETWEEN 1 AND 1000),
 note_sha text NOT NULL CHECK(note_sha ~ '^[0-9a-f]{64}$'),
 audit_id uuid NOT NULL,
 created_at timestamptz NOT NULL DEFAULT now(),
 UNIQUE(source_task_id,note_sha)
);
CREATE INDEX ai_control_knowledge_scope ON ai_control_knowledge(actor_id,domain,agent_key,created_at DESC);
