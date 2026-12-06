# JAVA-03E — Dispatch authorization and private input verification

Source `b83765e3921c8526a4aed73ca912e7061802eed6` on `feature/agent-dispatch-authorization-java-03e`. Parent `4b873893c5a9d1e8807dd8f25deb279e1fc5e46c`. Tested source tree `e15613f9cdfe17cf90c1df541bbebd0e1a55d924`.

The internal authorization service uses the existing verified Director identity. An explicit authorization call issues a grant for one in-flight claim and its immutable intent. The grant binds the task, actor, operation and role, request and batch IDs, lease, version and fence, private input, policy commits, public repository and exact result target. Its expiry must fall within the existing lease. The evidence store persists consumption and enforces single use. Authorization remains off by default because there is no runtime wiring.

The private GitHub reader restricts credentials and reads to one configured repository. It verifies the repository ID and private visibility, walks the exact commit and tree to the expected regular file, and reads only the resulting pinned blob. Authorization independently verifies the Git blob hash and SHA-256 from the returned bytes. The reader bounds the response and wait time, rejects redirects and propagates sanitized errors so ambiguous reads cannot authorize dispatch.

## Verification

- JDK 21.0.13.1 and Maven 3.9.11 compiled the full backend. With an explicit Mockito agent and PostgreSQL 18.1, the full suite had 422 passes, no failures or errors, and 3 skips. Two legacy tests passed in a separate run with the literal IPv4 database URL. The production copy test remained outside the authorized local scope.
- Eleven new tests covered a missing or unauthorized Director, disabled use, exact claim binding, operation and policy mismatch, expiry, private GitHub object identity, truncated trees, symlinks, altered input bytes, invalid or unavailable responses, missing credentials and cancellation of an oversized response stream.
- Both PostgreSQL harnesses passed all 37 orchestration cases, the opt-in private fixture chain passed, clean Flyway migration and V85 upgrade reached V124, and Spring application startup succeeded.
- GitHub metadata responses in the Java tests were simulated. The separate current-session connector read verified access to the private repository and the four immutable fixture byte sets. No runtime credential was supplied to Java.

## Resume

Wire a separately authorized Director action to the existing audited preflight. Load trusted public and private repository identities, policy pins and the allowed operation from server-owned settings. Validate a scoped private read credential in an isolated runtime without logging it. Connect the public transport only through the durable single-use permit. The bounded queue, public PR adapter, verified result ingestion, correction history, studio integration and live pilot remain open. Source for earlier unchanged reproduction commands is in [JAVA-03D](MEDIAOS_JAVA_03D_RECEIPT_BACKED_LEDGER_20261206.md).
