-- Recovery grants are separate from the historical ledger. Standard grants retain their original bounds.
ALTER TABLE ai_engineering_run
 ADD COLUMN recovery_source_run uuid UNIQUE REFERENCES ai_engineering_run(id),
 ADD COLUMN recovery_source_commit text,
 DROP CONSTRAINT ai_engineering_run_max_calls_check,
 ADD CONSTRAINT ai_engineering_run_max_calls_check CHECK (
   (recovery_source_run IS NULL AND recovery_source_commit IS NULL AND max_calls BETWEEN 3 AND 10)
   OR (recovery_source_run IS NOT NULL AND recovery_source_commit IS NOT NULL
       AND recovery_source_run='ec8ea3b6-96a1-4ab3-96e6-daf27dc66c80'
       AND recovery_source_commit='e602699004c47edce04ac51ad5429a90e4048d2d'
       AND production_target IS NULL AND max_calls=1 AND max_micros=329492 AND correction_round=0)
 );
