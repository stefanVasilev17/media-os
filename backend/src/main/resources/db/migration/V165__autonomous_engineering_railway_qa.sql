-- Preserve any legacy receipts, but do not adopt or execute old workflow grants.
ALTER TABLE ai_engineering_run DROP CONSTRAINT ai_engineering_qa_receipt,
 ADD COLUMN qa_deployment_id uuid,
 ADD COLUMN qa_target text,
 ADD CONSTRAINT ai_engineering_qa_receipt CHECK (
   (qa_run_id IS NOT NULL OR qa_deployment_id IS NOT NULL) = (qa_state IN ('PENDING','PASSED','FAILED','UNAVAILABLE'))
   AND (qa_deployment_id IS NULL OR (qa_run_id IS NULL AND qa_target IS NOT NULL))
 );
UPDATE ai_engineering_run SET qa_state='UNAVAILABLE' WHERE qa_run_id IS NOT NULL AND qa_state='PENDING';
UPDATE ai_engineering_run SET qa_state='UNCERTAIN' WHERE qa_state='DISPATCHING';
UPDATE ai_engineering_run SET qa_state='NOT_RUN' WHERE qa_state='AUTHORIZED';
UPDATE ai_engineering_run SET state='CANCELLED',phase='QA_AUTHORIZATION_CHANGED',cancel_requested=true,updated_at=now()
 WHERE state='QUEUED';
