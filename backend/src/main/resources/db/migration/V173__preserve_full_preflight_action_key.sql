-- Preserve exact action binding for long Director routes; existing audits remain unchanged.
ALTER TABLE production_preflight_audit ALTER COLUMN action_key TYPE text;
