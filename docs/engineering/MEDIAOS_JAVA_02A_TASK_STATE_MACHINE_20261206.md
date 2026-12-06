# JAVA-02A — Isolated agent task state machine
Status: JDK-only lifecycle candidate compiled and 36/36 smoke checks executed. Not a durable ledger, not connected to MediaOS endpoints or dispatch. JAVA-01 full Maven/private fixture gate remains open.
Base: feature/agent-validation-foundation-java-01 at 67df10a8e127cce6f140f2a83114edf21696ac31. No existing files changed.

## Scope
One task/attempt lifecycle, separate from the batch-level Concept workflow and existing G01–G05 Director approvals. Role and pilot revision are derived from operation. Plans bind request UUID, batch correlation UUID, attempt, trusted input SHA-256, three policy commits, expected result target and deadline. Targets are syntactically checked; trusted server must separately verify repo/branch authorization and privacy. No direct user or agent deserialization of server-owned snapshots. No external calls, Spring wiring, database writes, permission grants or paid operations.

RECEIVED -> PREFLIGHT_PASSED -> DISPATCHING -> DISPATCHED -> RESULT_RECEIVED -> CONTRACT_VALIDATED.
DISPATCHING/DISPATCHED -> UNKNOWN on timeout or ambiguity. UNKNOWN can reconcile to RESULT_RECEIVED with independently verified, exact request/operation/attempt/fence/target-bound evidence, or FAILED only when trusted reconciliation confirms no dispatch. UNKNOWN cannot claim a new dispatch. Pre-dispatch cancel only; preflight denial, contract rejection or conflicting result can block. No approval or automatic next-agent dispatch in this class.

Version increments on each accepted transition; dispatch fence is claim version, scoped by request and attempt. All snapshots immutable. The class returns proposed transitions; it does NOT atomically claim anything by itself. Caller must commit each state via database CAS and append audit in same transaction before external side effect. A late or duplicate result is rejected as a transition, not itself proof of idempotent ingestion; future ledger/reconciliation must distinguish exact replay from conflict. contractValidated is an internal trusted-call boundary, not a validator receipt by itself. It must only be invoked after actual deterministic validation of bound bytes. No model claims, public comments, missing callbacks or timeouts authorize progression or retry.

## Actual execution
OpenJDK/javac 21.0.12.1. Compiled production class and JDK-only smoke suite and ran main. 36/36 passed: 35 single-process lifecycle scenarios and one 32-contender CAS test using AtomicReference (one winner). GitHub readback blobs match exact locally compiled sources:
- AgentTaskStateMachine.java b9005e3fc1d6addf8ab348f88067389061b8727b
- AgentTaskStateMachineSmoke.java c9a52bb9db291c429d8ca94ca78ad27511ec19b4
Test is synthetic, no real agent outputs, repository or database calls. JUnit wrapper added but not executed. In-memory CAS is NOT PostgreSQL concurrency or distributed exactly-once evidence.
Reproduce from backend on JDK 21:
```
javac -d /tmp/mediaos-java02a-classes src/main/java/com/architecturalthinking/mediaos/orchestration/AgentTaskStateMachine.java src/test/java/com/architecturalthinking/mediaos/orchestration/AgentTaskStateMachineSmoke.java
java -cp /tmp/mediaos-java02a-classes com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachineSmoke
```

## Next gate
JAVA-01: actual ConceptContract and all chain JUnit tests, including private fixture test, remain required. Maven, required Jackson/Spring/JUnit dependencies and Maven Central connectivity were unavailable in this runner. PostgreSQL executable/client unavailable. Do not mark full module ready. JAVA-02B: design and implement durable task ledger + atomic CAS, append-only audit, unique request/attempt and result identity, test competing DB claims and restart recovery on an authorized isolated PostgreSQL runner. JAVA-03: transactional outbox and scoped dispatch; do not make real dispatch until JAVA-01/02 gates pass. Keep feature default OFF, no production migration, deployment, merge or GitHub Actions. No new Railway infrastructure.
