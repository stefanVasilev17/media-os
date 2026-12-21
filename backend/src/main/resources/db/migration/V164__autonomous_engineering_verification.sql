-- Existing approvals never acquire new execution authority through migration.
ALTER TABLE ai_engineering_run
 ADD COLUMN qa_state text NOT NULL DEFAULT 'NOT_REQUESTED' CHECK (qa_state IN
   ('NOT_REQUESTED','AUTHORIZED','NOT_RUN','DISPATCHING','PENDING','PASSED','FAILED','UNAVAILABLE','UNCERTAIN')),
 ADD COLUMN qa_run_id bigint CHECK (qa_run_id > 0),
 ADD COLUMN qa_checked_at timestamptz,
 ADD COLUMN qa_maven text CHECK (qa_maven IN ('PASSED','FAILED','NOT_RUN')),
 ADD COLUMN qa_frontend text CHECK (qa_frontend IN ('PASSED','FAILED','NOT_RUN')),
 ADD CONSTRAINT ai_engineering_qa_receipt CHECK (
   (qa_run_id IS NOT NULL) = (qa_state IN ('PENDING','PASSED','FAILED','UNAVAILABLE'))
 );
