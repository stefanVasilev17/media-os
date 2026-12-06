# JAVA-03B — Transport-neutral trigger delivery and reconciliation

Status: isolated Java policy and synthetic adapter verified. No live GitHub transport, durable permit, queue scanner, authorization integration, durable receipt, application bean or activated Work event trigger. No production dispatch. Roadmap item 08 remains IMPLEMENTED_PARTIAL.

Base: feature/agent-request-outbox-java-03a at f16409087c3e49a4cac752029013d0d777421860. Exact source commit: 76bfd97c8618de5c2bc1b6e417a1f58a0f365e08.

## Delivery policy

- AgentTriggerDelivery accepts a trusted server-owned DISPATCHING task snapshot and immutable intent; checks exact repository allowlists, plan binding, version/fence, lease, deadline and interruption. Reconciliation is a read-only method.
- PublicRequest carries only the public repository, pinned base, deterministic branch/path/title and opaque marker. The private input pin is not passed to the public Port. No private payload or credentials stored or sent by this module.
- Inspect before writing. Observation.complete is a strict requirement on the future trusted adapter: independently read branch and current base, enumerate all-state candidates by exact head OR title (deduplicate by PR identity; no incomplete pagination), verify full diff, exact head parent and marker bytes. A missing or failed lookup must not be manufactured into complete absence. The Java policy does not itself fetch/verify the underlying Git history.
- Confirm only a single open, unmerged draft in the same allowlisted repository, main at the pinned base, exact head ref/commit and actual branch head, exactly one parent equal to pinned base, exact title, empty body, one added expected marker, exact bytes and computed Git blob hash. Strict base drift, closed/merged PR, forks, duplicate candidates, mismatched files or markers block the pilot. The head ref/commit and ancestry evidence come from the trusted adapter; not an agent receipt.
- Only a complete empty observation with unchanged base and no branch can reach PermitGate.consume. This is eligibility to attempt a first write, NOT evidence that prior work failed. The future gate must atomically consume a durable single-use permit for the exact committed task/version/fence/intent; validate authenticated authorization, verified private input and knowledge pins, current lease/deadline. False or ambiguous gate consumption never authorizes a write. Recheck local eligibility after consumption; never reset a permit because a lease expires or a response is missing.
- After gate consumption, call Port.createDraft at most once in the invocation, then inspect again. Future port must implement bounded branch/marker/PR creation without retries, stop at any uncertainty and avoid sensitive public content. Timeouts, partial branch writes and missing PR remain UNKNOWN; no automatic retry. An exact already-existing trigger is readback evidence, not a new write. The fake permit provides only single-process CAS. Real cross-process safety depends on a durable permit, trusted authorization and live transport contract.
- Decision outcomes TRIGGER_VERIFIED, UNKNOWN, CONFLICT, NO_WRITE. A verified trigger receipt is PR number/head commit/marker blob evidence, not a task state update, proof of webhook delivery, agent execution, result success or approval. A NO_WRITE result is not proof of no earlier remote side effect. Future result/receipt processor must durably bind it and handle conflicting/repeated receipts. Never call confirmedNotDispatched merely because a lookup is empty.
- No changes to existing state machine, ledger, migrations, production code wiring or protected roadmap. No remote agent requests created by this implementation. Current pilot remains attempt one only; moved base requires review, not auto-rebase or alternate destination.

## Actual execution evidence (2026-12-06)

OpenJDK 21.0.12.1. Compiled exact previous AgentTaskStateMachine.java and AgentRequestIntent.java plus new AgentTriggerDelivery.java and AgentTriggerDeliverySmoke.java with javac --release 21 -Xlint:all -Werror; exit 0. Ran new JDK-only main; 35/35 named checks passed, including exact readback, repeat invocation without write, timeout-before/after side effect, partial branch, lookup/pagination failure, base drift, duplicate candidates, 17 malformed/mismatched PR cases, branch head mismatch, permit refusal/ambiguity, eligibility/expiry, repository allowlist, read-only reconciliation, defensive byte copy and 32 competing in-memory invocations with one simulated create. No real GitHub transport or DB exercised. Earlier 15 request and 36 lifecycle checks are historical; not rerun by this step.

Local Git blob identities and GitHub readback:
- AgentTaskStateMachine.java b9005e3fc1d6addf8ab348f88067389061b8727b
- AgentRequestIntent.java 3288263b6f663ef5119fa5ed406a8891c74b352b
- AgentTriggerDelivery.java 63fd54168fd930b273de0c5c97456ac849b5f85b
- AgentTriggerDeliverySmoke.java bc17047594106d2bc4ab6dcd3959cf36be94cd2e

Reproduce from backend on JDK 21:
```
javac --release 21 -Xlint:all -Werror -d /tmp/mediaos-java03b-classes src/main/java/com/architecturalthinking/mediaos/orchestration/AgentTaskStateMachine.java src/main/java/com/architecturalthinking/mediaos/orchestration/AgentRequestIntent.java src/main/java/com/architecturalthinking/mediaos/orchestration/AgentTriggerDelivery.java src/test/java/com/architecturalthinking/mediaos/orchestration/AgentTriggerDeliverySmoke.java
java -cp /tmp/mediaos-java03b-classes com.architecturalthinking.mediaos.orchestration.AgentTriggerDeliverySmoke
```

Maven and psql executables still absent in local runner; JAVA-01 full Maven/private-fixture validation and combined JAVA-02B/03A 19 PostgreSQL scenarios/full Flyway gate remain NOT RUN. No production DB access, no paid calls, no deployment, no merge, no live agent dispatch or automation changes.

## Next gate

JAVA-03C: implement durable single-use permit and immutable trigger receipt binding on existing PostgreSQL with atomic CAS/unique constraints and restart/ambiguity tests; integrate an authenticated authorization and actual input verification boundary. Close existing Maven/private-fixture and PostgreSQL/Flyway gates before live dispatch. Build a scoped live GitHub adapter only after explicit review of remote identity, bounded I/O, permissions and event trigger contract; no actual trigger creation until all gates and separate authorization. JAVA-04 result ingestion remains next roadmap item. No new services, GitHub Actions, production migration or paid operations.
