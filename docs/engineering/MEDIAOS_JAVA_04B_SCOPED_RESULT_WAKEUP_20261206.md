# JAVA-04B — Scoped default-off result wake-up candidate

Source `5a39afa44c2a16cc94fc79d4e08666f6a6418b58`, branch `feature/agent-result-ingestion-java-04a`; tree `861706fdcef9fcd93e1a509686db8cb7c7cc6d33`. Parent `ab4ee1bf34b67c7b8f15ad99ddeda8f4bf15f4fa`. Prior full Maven/DB baseline remains `d7c6f467cb3b8a82b234eeccfcfef6f61084e23e`.

## Runtime boundary

- Both `mediaos.agent-result.enabled=true` and `mediaos.worker-auth.enabled=true` are required for Spring receiver/controller creation; absent flags leave it off. Server-owned settings: `mediaos.agent-result.private-repository`, `mediaos.agent-result.private-repository-id`, `mediaos.agent-result.private-read-token`. No network call on startup; no configured values or secrets in Git.
- Exact POST route `/api/v1/worker/agent-results/{requestId}/wake-up` uses existing WorkloadSecurityConfiguration, WorkloadIdentityFilter and credential service. V126 extends the existing scope allowlist, requiring AGENT_RESULT to be service-scoped (no job_id). Only the dedicated signal credential can access this route; no CPU/GPU/runner token reuse. No credential was issued. An authenticated signal is not result evidence.
- The controller passes only request UUID and verified credential ID to the bounded verifier; a one-per-backend-instance semaphore returns 429 when busy. No unbounded queue, no thread/process provisioning, no new Railway services and no public write. Exact receipt, private repository identity, result base, path, byte hash and lineage remain verified by the existing processor and transactional ledger. SQL failures produce a sanitized 503. Repeated signals are safe according to the existing ledger protocol; the external sender must handle 429/deferred/missing responses. Durable scheduling/recovery of lost signals and automatic dispatch remain separate pending work.
- Global preflight continuation is restricted to the exact POST and verified AGENT_RESULT identity without episode override. It does not issue Director authority or bypass the result processor's receipt checks. The forthcoming audited Director action must establish the expected scope before dispatch.

## Verification

Source `5a39afa44c2a16cc94fc79d4e08666f6a6418b58` (runtime candidate `ab4ee1bf34b67c7b8f15ad99ddeda8f4bf15f4fa`). Added default-off `POST /api/v1/worker/agent-results/{requestId}/wake-up`, dedicated signal-only service-scoped workload credential, bounded one-at-a-time verification (HTTP 429 on contention), and V126 credential-scope migration. Controller receives only request ID; processor retrieves exact persisted receipt, expected scope and private result bytes. Existing global preflight recognizes the verified workload continuation; no new creative operation or dispatch authority. Added context, controller, route, HTTP auth and preflight tests. Exact GitHub `WorkloadRoute.java` blob `eff98d8ff2647882dd8fa1e7ce9b371f8ee9c125` compiled with JDK21 `javac --release 21 -Xlint:all -Werror`; standalone 29/29 route checks PASS. New Maven/JUnit, actual PostgreSQL V126/Flyway, four-operation ingestion and normal HTTP integration tests NOT RUN (runner unavailable). No live credentials, activation, merge, deployment, paid operations or GitHub Actions invoked. This is a result-receiver candidate, not an automatic dispatch worker or full API-to-agent workflow.

Current isolated runner has OpenJDK 21.0.12.1. No Maven, PostgreSQL, Docker, JDBC/Jackson/JUnit dependency jars or direct GitHub DNS. The exact WorkloadRoute Git blob was copied into a temporary verification directory and checked with `git hash-object` before compilation. Commands (temporary RouteSmoke harness):
```
javac --release 21 -Xlint:all -Werror -d classes src/com/architecturalthinking/mediaos/system/WorkloadRoute.java src/RouteSmoke.java
java -cp classes RouteSmoke
```
29/29 assertions: canonical and uppercase UUID; parsed UUID identity; GET/PUT/PATCH/DELETE/HEAD/OPTIONS/null methods denied; ten invalid path cases including missing/empty ID, short UUID, malformed UUID, extra path, query string, dispatch, encoded slash and null; nine existing CPU/GPU/runner route checks. This is route-policy evidence only, not Spring Security or live HTTP verification. Repository JUnit coverage is written and unexecuted.

## Resume

1. On the prior disposable local JDK21/Maven/PostgreSQL runner, run the focused `AgentResultContractTest,AgentResultProcessorPostgresTest,AgentResultWakeupTest,WorkloadRouteFactoryTest,GlobalCreationPreflightFilterTest,WorkloadHttpAuthorizationTest,WorkloadCredentialOfflineAdminTest` suite, then full Maven and clean/upgrade Flyway through V126. Preserve the dedicated localhost ledger guards. Record exact outcomes and fix failures before runtime activation.
2. Connect server-owned trusted result scope and private input preparation to the audited Director API action; persist/verify authorization through existing ledger/permit, connect bounded dispatch worker and safe recovery. No caller-supplied result pins or unverified public receipts. No new framework. The initial topic-to-private-request producer and Concept Studio/UI integration remain unimplemented.
3. Separately approve scoped runtime credentials, trigger/callback activation and a live pilot. No production activation is implied by this commit.
