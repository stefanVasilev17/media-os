-- Isolate imported package planning from legacy episode and engineering tasks.
ALTER TABLE ai_control_task ADD COLUMN package_id uuid REFERENCES episode_package_import(id);
ALTER TABLE ai_control_task DROP CONSTRAINT ai_control_task_check;
ALTER TABLE ai_control_task ADD CONSTRAINT ai_control_task_scope_check CHECK (
    (domain='PRODUCTION' AND ((episode_id IS NOT NULL AND package_id IS NULL)
        OR (episode_id IS NULL AND package_id IS NOT NULL AND package_id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid)))
    OR (domain='ENGINEERING' AND episode_id IS NULL AND package_id IS NULL)
);
CREATE INDEX ai_control_task_package_scope ON ai_control_task(actor_id,package_id,agent_key,created_at DESC);
CREATE TABLE ai_control_package_audit (
    id uuid PRIMARY KEY,
    package_id uuid NOT NULL REFERENCES episode_package_import(id),
    actor_id text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
