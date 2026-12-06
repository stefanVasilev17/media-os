# JAVA-03A — Transactional outbox and opaque request intent

Status: compiled and tested JDK-only request contract; JDBC outbox candidate implemented; real PostgreSQL and full Flyway migration execution NOT RUN. No remote request producer, GitHub writes for agent requests, automation activation, runtime bean, scheduler, agent dispatch or production deployment. This is the first part of roadmap item 08 (JAVA-03), not its completion.

Base: feature/agent-task-ledger-java-02b at 6585e9b232ecca3015de7d9f055ca034cc511657. Exact implementation source commit: 8900c83e2866136c763ad05066ad496d5cf10988.

## Design

- AgentRequestIntent binds request UUID, operation, attempt one, private input repo/commit/path/blob and SHA-256 to a trusted Plan; input must already have been fetched and verified independently by the future transport. Public repository differs from private repository. Public base is an immutable commit. These syntactic checks do not prove repository privacy, commit ancestry, permissions or authorization.
- Public marker is exactly two keys (requestId, operation), UTF-8 with newline. Deterministic branch/path/title derived solely from UUID. No topic, script, result, private pins or credentials in the public marker. Proposed title prefix MEDIAOS-AGENT (not existing TEST trigger). No such automation is configured or started by this change.
- AgentTaskLedger.prepare atomically inserts task, initial audit and immutable agent_dispatch_intent in one existing JDBC transaction. Exact plan/actor/intent replay returns existing state; a different intent or legacy task without intent fails closed. Preparation returns RECEIVED, not PREFLIGHT_PASSED. Outbox carries metadata refs only.
- V123 adds agent_dispatch_intent and DML immutability trigger; primary key/foreign key bind one intent to one task. Task ledger remains the single source of lifecycle state; no competing delivery status field. Privileged DB administration remains a separate trust boundary. The combined migration is not applied anywhere.
- claimPrepared requires an exact stored intent, preflight-passed task and valid lease, and uses the existing version/fence/status CAS and audit transaction. Legacy claim cannot claim a prepared task. A returned local claim does not prove a remote trigger exists. Existing legacy create/claim retained for isolated compatibility; production must use authenticated prepared path only.
- No network calls, dispatch, retry, authorization grants or approvals. The future producer must verify actual private input bytes, source pins, allowlisted repositories and authenticated authorization; make all remote writes only after committed claim and separate gate; reconcile ambiguous writes by exact remote identity and never blindly retry. No distributed exactly-once claim. Bounded queue scanning, dispatch authorization binding, remote branch/marker/PR creation and readback, durable receipt, timeout recovery, clock policy and retention still open. One operation per batch and attempt one remain pilot restrictions.

## Actual verification (2026-12-06)

Local OpenJDK 21.0.12.1. Compiled AgentTaskStateMachine, AgentTaskLedger, AgentRequestIntent and three JDK-only smoke classes with javac --release 21 -Xlint:all -Werror, exit 0.
- AgentRequestIntentSmoke: 15/15 PASS (all operations, exact marker bytes, deterministic paths/title, no private pins, identity/operation/attempt/hash/scope/path rejection).
- AgentTaskStateMachineSmoke: 36/36 PASS rerun, including in-memory CAS; not PostgreSQL evidence.
- AgentTaskLedgerPostgresSmoke: compiled; guard tested without opt-in, NOT RUN exit 2 before connection. 12 existing + 7 new DB checks written, none executed. New tests include 16 concurrent prepares, intent replay conflict, no legacy attachment, rollback on intent insert failure, preflight/claim guard, 32 competing DB claims, immutable outbox enforcement.
- Exact local source and GitHub blob identities: AgentRequestIntent.java 3288263b6f663ef5119fa5ed406a8891c74b352b; AgentTaskLedger.java aa10127867a561dd7b79000728d84b52c32200f8; AgentRequestIntentSmoke.java bcc48aac4aa025bf3cab9c4e11a00b1dadf63162; AgentTaskLedgerPostgresSmoke.java a08ac03d002cc231391d448b75e46493b85ca321; V123__agent_dispatch_intent.sql 568f1102468e114634140b90a6fefe5f06ce2a11.
- Maven, Jackson/Spring/JUnit dependencies and local PostgreSQL runner/driver still unavailable. Full JAVA-01 actual validation, combined V122/V123 integration and full Flyway chain NOT RUN. No production DB access, no GitHub Actions, no paid calls, no deployment.

## Reproduce

From backend (JDK 21):
```
javac --release 21 -Xlint:all -Werror -d /tmp/mediaos-java03a-classes src/main/java/com/architecturalthinking/mediaos/orchestration/AgentTaskStateMachine.java src/main/java/com/architecturalthinking/mediaos/orchestration/AgentTaskLedger.java src/main/java/com/architecturalthinking/mediaos/orchestration/AgentRequestIntent.java src/test/java/com/architecturalthinking/mediaos/orchestration/AgentTaskStateMachineSmoke.java src/test/java/com/architecturalthinking/mediaos/orchestration/AgentRequestIntentSmoke.java src/test/java/com/architecturalthinking/mediaos/orchestration/AgentTaskLedgerPostgresSmoke.java
java -cp /tmp/mediaos-java03a-classes com.architecturalthinking.mediaos.orchestration.AgentRequestIntentSmoke
java -cp /tmp/mediaos-java03a-classes com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachineSmoke
```

The DB harness in this branch supersedes the V122-only invocation in the historical JAVA-02B handoff: V123 is required for the legacy claim guard and new prepared flow. Use the same explicit opt-in environment and dedicated disposable localhost DB as JAVA-02B (not a production tunnel); provide both migration paths and a locally installed approved JDBC driver:
```
java -cp "/tmp/mediaos-java03a-classes:/absolute/path/postgresql.jar" com.architecturalthinking.mediaos.orchestration.AgentTaskLedgerPostgresSmoke src/main/resources/db/migration/V122__agent_task_ledger.sql src/main/resources/db/migration/V123__agent_dispatch_intent.sql
```
Harness creates/drops random schema only; direct DDL smoke does not replace full Flyway chain. Never log credentials.

## Next gate

JAVA-03B: implement transport-independent request delivery/reconciliation contract and verified remote identity checks using fake/synthetic adapters first; no live dispatch until actual JAVA-01 Maven/private fixture, JAVA-02B and JAVA-03A PostgreSQL/Flyway tests, authenticated authorization, allowlists and explicit dispatch permissions pass. General-purpose Work automation activation needs separate scoped review. Existing Director gates, lean infrastructure, protected artifacts and cost restrictions remain unchanged.
