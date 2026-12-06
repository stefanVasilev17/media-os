# JAVA-02B — Persistent task ledger candidate

Status: JDBC ledger and metadata-only migration implemented on isolated branch. Exact Java sources compiled with JDK 21 and warnings treated as errors. PostgreSQL execution, full Flyway migration chain and JAVA-01 Maven/private fixture gate remain NOT RUN. No application bean, endpoints, scheduler, agent dispatch, approval or deployment.

Base: feature/agent-task-state-machine-java-02a at e3d332746fe64a5f2d53ed8dc665efb1bb4a7140. Implementation source commit a03696565c98ba05737aba60c61d20df332179f2.

## Scope and design

- AgentTaskLedger owns independent JDBC transactions (READ COMMITTED); creation uses unique request identity and exact plan/creator replay comparison. One attempt per batch/operation and unique result destination. Batch ID is a correlation UUID, not a foreign key to concept_batch, because generation can precede concept creation.
- State transitions call the actual AgentTaskStateMachine policy; conditional UPDATE checks request ID, previous version, fence and status. Audit insert is part of the same transaction. A lost CAS returns conflict; do not make a remote call based on an uncommitted claim. No automatic retry.
- Migration V122 adds agent_task and agent_task_audit with bounded metadata only; no existing data changed, no binary/media columns. Audit UPDATE/DELETE/TRUNCATE blocked by trigger under normal DML; privileged DDL/role administration remains a separate trust boundary. No audit retention policy or DB-role provisioning is implemented yet.
- UNKNOWN can reconcile through independently verified result evidence, or trusted confirmation of no dispatch. Exact accepted-result replay returns unchanged state; conflicting immutable result is rejected for caller quarantine. Concurrent identical result ingestion may produce a CAS conflict, requiring reread before a no-op; not a claim of distributed exactly-once. Commit/close ambiguity is surfaced to caller; no blind retry.
- No arbitrary transition function exposed; internal service calls must be authenticated and authorized before use. Result bytes, repository privacy/ancestry, identity and actual contract execution must be verified by future trusted transport/validator. Passing a digest is not itself proof of validation. No approval or spend authority in this code.
- Pilot intentionally allows attempt 1 only and one operation per batch. A general revision/retry model, cross-task sequencing, outbox atomic task+intent, authorization integration, database-time/clock-skew policy, retention and quarantine are future gates. Clock injected by trusted server and timestamps limited to microsecond precision. Do not expose this class directly to agent/client input.

## Execution evidence — 2026-12-06

OpenJDK 21.0.12.1. Compiled exact state machine, existing lifecycle smoke suite, new ledger and new PostgreSQL smoke harness with javac --release 21 -Xlint:all -Werror; exit 0. Existing lifecycle suite reran 36/36 PASS including in-memory CAS (not DB evidence). PostgreSQL harness invoked without opt-in and correctly returned NOT RUN / exit 2 before obtaining any connection. The twelve real DB scenarios are written, NOT RUN. No PostgreSQL driver/server/client, Maven or Maven Central connectivity in this runner. No production DB access. GitHub readback verified exact local source Git blobs:
- AgentTaskLedger.java: 2dec4f23d299dfd5d4a148cd69add27961a6b0c3
- V122__agent_task_ledger.sql: d5bf9e28e9876fcb329f2529f3d95c63aabcd4b9
- AgentTaskLedgerPostgresSmoke.java: 1e61677c7e83c2792bd70ebfcc8913e76ce1d001

## Reproduce in a separate authorized local runner

Compile the four Java files from backend with JDK 21:
```
javac --release 21 -Xlint:all -Werror -d /tmp/mediaos-java02b-classes src/main/java/com/architecturalthinking/mediaos/orchestration/AgentTaskStateMachine.java src/main/java/com/architecturalthinking/mediaos/orchestration/AgentTaskLedger.java src/test/java/com/architecturalthinking/mediaos/orchestration/AgentTaskStateMachineSmoke.java src/test/java/com/architecturalthinking/mediaos/orchestration/AgentTaskLedgerPostgresSmoke.java
java -cp /tmp/mediaos-java02b-classes com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachineSmoke
```
For DB test, provision a dedicated disposable local PostgreSQL database named mediaos_agent_ledger_test, NOT a tunnel/forward to production. Explicitly set MEDIAOS_AGENT_LEDGER_TEST_ENABLE=true, MEDIAOS_AGENT_LEDGER_TEST_URL=jdbc:postgresql://localhost:5432/mediaos_agent_ledger_test, MEDIAOS_AGENT_LEDGER_TEST_USER and MEDIAOS_AGENT_LEDGER_TEST_PASSWORD privately. Supply an approved local PostgreSQL JDBC driver JAR on the classpath:
```
java -cp "/tmp/mediaos-java02b-classes:/absolute/path/postgresql.jar" com.architecturalthinking.mediaos.orchestration.AgentTaskLedgerPostgresSmoke src/main/resources/db/migration/V122__agent_task_ledger.sql
```
The test creates/drops only a random schema in the dedicated test database, executes V122 directly, and checks 16 concurrent creation replays, actor and unique constraints, 32 competing DB claims, fresh ledger reload, expired lease, reconciliation and exact replay, conflict/digest guard, transaction rollback on audit failure, final validation and append-only enforcement. A direct V122 smoke test does not replace full Flyway chain testing. Do not run against production or log credentials. Run full JAVA-01 tests including immutable private artifacts independently; keep private files outside public Git.

## Next gate

Actual PostgreSQL 12 checks, full migration chain, actual JAVA-01 Maven/JUnit and private fixture tests must pass before dispatch integration. Then JAVA-03 durable transactional outbox and request producer, with no external dispatch until preflight/authorization and reconciliation gates pass. No GitHub Actions, merge, deploy, paid operations or new Railway infrastructure. Existing feature remains OFF.
