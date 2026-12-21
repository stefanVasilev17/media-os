-- Persist valid output-limited planning text without granting completion or tool access.
ALTER TABLE ai_control_task DROP CONSTRAINT ai_control_task_state_check;
ALTER TABLE ai_control_task ADD CONSTRAINT ai_control_task_state_check CHECK (
    state IN ('QUEUED','STARTED','WAITING_TOOLS','CONTINUING','COMPLETE','UNCERTAIN')
    OR (state='PARTIAL' AND package_id IS NOT NULL AND package_id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid)
);
ALTER TABLE ai_control_package_result DROP CONSTRAINT ai_control_package_result_state_check;
ALTER TABLE ai_control_package_result DROP CONSTRAINT ai_control_package_result_check;
ALTER TABLE ai_control_package_result ADD CONSTRAINT ai_control_package_result_state_check
    CHECK (state IN ('STARTED','COMPLETE','UNCERTAIN','PARTIAL'));
ALTER TABLE ai_control_package_result ADD CONSTRAINT ai_control_package_result_check
    CHECK ((state IN ('COMPLETE','PARTIAL') AND result_sha IS NOT NULL)
        OR (state IN ('STARTED','UNCERTAIN') AND result_sha IS NULL));
