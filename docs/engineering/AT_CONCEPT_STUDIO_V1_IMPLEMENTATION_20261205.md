
# Concept Studio V1 — isolated implementation candidate

Director approved Approval-Driven Production System v1.0 on 2026-12-05.
Baseline 946acf941c4aef285eebb0dbc21faf8d98ed5c6f. CS-01 reviewed actual workspace create/brief/stage rules, project uniqueness,
package import, all three Director security configurations, existing preflight and frontend routing,
growth policy and permanent lean infrastructure/storage policy.
Do not modify historical LOCKs. No provider, voice, render, release or deploy authorization.
Approximately 12 minutes and distinct paradox/mechanism/trade-off Shorts; Value Map is a later Story gate.

Feature property mediaos.concept-studio.enabled defaults false.
Existing mediaos.episodes.creation-enabled and writes-enabled still govern new workspace creation.
Existing next-number is advisory; project lock serializes Concept Studio allocations, unique constraint
fails closed on a competing legacy create. Concept-specific next-number includes package reservations.
Attach deliberately requires exact stored concept-derived brief and sources and untouched stages,
never overwrites them. No new services or media storage, no background jobs or provider calls.
No auto Research run. All alternatives retained by immutable revision rows; approved batch cannot
be revised. Exact revision/hash plus Director audit and idempotent request are required. API exposes
Research Ready only after durable association. UI imports bounded JSON generated elsewhere and shows server state.

Validation tests included are initial unit tests, not evidence of passing native builds or concurrency tests.
Before release: isolated PostgreSQL integration tests (rollback, concurrent clicks, conflicting keys,
legacy creation, attachment and protected package races), all auth modes including CSRF/preflight,
frontend mobile/keyboard and existing regression, native CI, actual authenticated pilot, backup/rollback
and explicit deployment approval. Do not enable feature until all gates pass. No automatic changes to EP006.
