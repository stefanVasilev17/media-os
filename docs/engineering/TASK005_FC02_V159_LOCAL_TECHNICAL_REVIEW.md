# TASK-005 FC-02 — V159 isolated-local technical review

- **Review date:** 2026-12-20
- **Scope:** additive database change only, as authorized by the local-development governance amendment in C1-FINAL §9 and `ADR_PARENT_ALLOCATION_AUTHORITY.md`.
- **Disposition:** technically scoped for isolated local implementation and focused disposable-PostgreSQL acceptance, subject to this review and passing acceptance. This is not DB/Platform approval, production approval, or evidence that implementation/tests have passed.
- **Baseline:** V158 remains the latest prior migration; recorded SHA-256 `52ffe2ff83f7411823c8b01cd91e557038b749f395d09e60b5eb5ee00c5bd304`. Protected `backend/src/main/resources/application.yml` SHA-256 `4f5183cc7ca895e6c4769083b93cdbd8541e2b0d771bb3bf0eac3377be19666b`.

## Intended additive change

Add nullable `ai_engineering_parent_plan.parent_allocated_micros BIGINT` in V159, with no default and no data rewrite/backfill. `NULL` means unknown and remains non-executable; zero is representable but does not establish provider-free operation or authority. A present value is constrained to `0 <= value <= max_micros` and immutable after row creation. Existing gateway reservations remain the only actual financial ledger.

Extend, without editing V158, its parent-child allocation guard so child allocations plus the immutable parent allocation cannot exceed the already-authorized envelope. Preserve the existing parent-row `FOR UPDATE` serialization so concurrent child inserts/updates serialize against that aggregate check. Extend the existing parent-plan immutability guard to include the new authority field; do not alter the other immutable bindings or lifecycle rules. No legacy allocation may be inferred from counters, charges, reservations, or child rows.

## Threats and invariants reviewed

- No `NOT NULL`, default positive amount, fixed percentage, currency default, or fabricated estimate.
- No backfill, parallel ledger, reservation, provider, Java/API, production configuration, or authorization change in this migration.
- Negative and over-envelope parent allocations reject; zero differs from `NULL`.
- Parent allocation is immutable; attempts to change a known value or convert a legacy `NULL` into apparent authority reject.
- Child allocation aggregate includes the parent slice and is serialized on the parent row; competing child writes cannot independently pass against a stale aggregate.
- Existing V158 migration bytes/checksum and protected application configuration must remain unchanged.

## Focused acceptance plan

On disposable local PostgreSQL only: (1) Flyway fresh migration through V159; (2) upgrade a V158 database containing legacy parent rows and standalone run/ledger sentinels; (3) verify legacy values remain `NULL`; (4) accept bounded zero and positive values; (5) reject negative and above-envelope values; (6) reject parent-allocation mutation including `NULL` to non-`NULL`; (7) reject child slices whose sum with the parent allocation exceeds the envelope; (8) use two concurrent database sessions with barrier-controlled child allocations and verify the aggregate ceiling cannot be exceeded; (9) verify V158 and `application.yml` hashes; (10) capture SQL/test logs, cleanup, hashes, and exact pass/fail counts. Do not connect to production, production-clone, shared, or staging databases.

The migration must not be treated as locally accepted until the focused automated acceptance and documented technical review are both present. Runtime integration and C2-B5-D remain separate work packages and require their own focused review/tests. All applicable Finance, Security, API/Operations, Platform, external, legal, contractual, organizational, and production gates remain active for the operations they govern.
