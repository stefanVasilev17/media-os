# JAVA-03F — Scoped public GitHub trigger transport

Source `4aa3365a658e6fb148b5c1a2f108002d7b2f7903` on `feature/agent-github-trigger-java-03f`. Parent `5eade0c619040ef25ddb041e8673a16f0447b0f2`. Tested source tree `111abb7e8eb4c84e23e790a0291eaa3bfae0ba30`.

The transport verifies the configured public repository, current base, branch, all-state PR lookup by exact head or title, commit parents, changed file and marker bytes. An incomplete scan, unknown response or conflicting evidence blocks progression. The REST client caps requests at eight seconds, connection setup at four seconds and response bodies at 512 KiB. Pagination uses 25 PRs per page with a maximum of 20 pages and follows a next-page indicator on short pages. Repositories beyond that scan bound need an approved lookup strategy before this transport can authorize a write.

After the caller consumes the durable permit, the adapter rechecks refs, creates the marker tree and commit, and creates the branch without a forced update. It verifies the actual marker commit and checks both refs again before opening a draft PR. It checks the remaining lease before every write and does not retry an uncertain create. A partially created branch remains recoverable through read-only reconciliation. GitHub PR creation takes a branch ref, so concurrent ref edits cannot be made atomic with the preceding REST check. The future handler must enforce the same pinned identity before starting the private agent, and activation requires separate approval.

## Verification

- JDK 21.0.13.1 and Maven 3.9.11 compiled the full backend. With an explicit Mockito agent and PostgreSQL 18.1, the full Maven suite recorded 429 passes, zero failures or errors, and three skips. Two legacy tests passed in a separate run with the literal IPv4 database URL, for 431 distinct passing tests. The production copy test remained outside the authorized local scope.
- Seven adapter tests used simulated GitHub responses. They covered exact draft creation and replay, an ambiguous branch response, mismatched commit readback, pagination exhaustion, title collisions, repository and marker scope, and lease expiration before PR creation.
- Both PostgreSQL harnesses passed all 37 orchestrator cases. All four original private fixtures passed, Flyway reached V124 on clean and V85 upgrade schemas, and the Spring application context started. Commands are in the [JAVA-03D handoff](MEDIAOS_JAVA_03D_RECEIPT_BACKED_LEDGER_20261206.md).

## Resume

The adapter and authorization are internal and have no runtime endpoint or worker wiring. A production-safe continuation needs an audited Director authorization action, an isolated runtime with separately scoped public-write and private-read credentials, a bounded worker, and the approved event and result protocol. JAVA-04 must bind the result to the trusted expected private repository, branch, base ancestry, exact path and policy pins before advancing the receipt-backed ledger. JAVA-05 correction history, JAVA-06 Concept Studio integration and the separately approved JAVA-07 pilot remain pending.
