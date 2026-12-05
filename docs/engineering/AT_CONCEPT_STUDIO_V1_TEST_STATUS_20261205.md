
# Concept Studio V1 QA candidate
Added contract validation, identity/feature-flag, audited preflight and an isolated PostgreSQL
migration/parallel approval/idempotency/rollback test. The database test runs only if
CI_POSTGRES_URL matches the existing localhost GitHub CI service. It never uses Railway.
These tests are submitted, not yet executed or claimed passing. Attachment, package race,
actual browser, current native lock/regression and deployment pilot remain release gates.
Feature remains default OFF. No existing release or media was changed.
