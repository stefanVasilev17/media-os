ALTER TABLE ai_control_task ADD COLUMN parent_task_id uuid REFERENCES ai_control_task(id);
ALTER TABLE ai_control_task ADD CONSTRAINT ai_control_task_not_own_parent CHECK(parent_task_id IS NULL OR parent_task_id<>id);
