# JAVA-03D — Receipt-backed ledger progression

Source commit `a27a51d5df767cda5536fcddf04790636e47b3e9` on `feature/agent-receipt-ledger-java-03d`. Parent `a1dd97f2d2c91bd46aefb2f7f02e2bfcadbef9e4`. Tested source tree `57f8e4462a6771e5a197d79b4b865b0e16d2031c`.

Prepared tasks require the exact committed intent, consumed permit, DISPATCHING audit record and verified trigger receipt to confirm dispatch or accept a result. The ledger serializes these operations on the task row and commits each state change with its audit. The evidence store commits the receipt before the ledger transaction. After a process interruption or ambiguous commit, a caller can re-read the task and replay the same receipt. An identical result returns the stored snapshot. A different receipt or result fails before changing state. An UNKNOWN task can receive a verified late result after evidence is recorded. Credentialed dispatch and private result verification are separate caller responsibilities.

The original PostgreSQL run exposed a race in concurrent task creation. PostgreSQL could report the batch-operation constraint before the request primary key even when concurrent requests were identical. The ledger now rolls back the insert to a savepoint after a uniqueness error and reconciles the winner by request ID and exact identity. It rethrows the original database error for unrelated uniqueness conflicts. The existing 16-way create and prepare cases verify both paths alongside the distinct conflict checks.

## Verification

- Temurin JDK 21.0.13.1 and Maven 3.9.11 compiled the full backend. With an explicit Mockito agent, the Maven suite finished with 411 passes, 0 failures, 0 errors and 3 skips on local PostgreSQL 17.7 and again on 18.1. The two existing tests that require the literal IPv4 database URL passed in a separate run on 18.1. The production copy test requires independently authorized production-copy inputs and was skipped.
- `PrivateAgentFixtureTest` passed against all four original immutable artifacts. Git blob identities matched and SHA-256 digests were independently computed. Fixture bytes and pins stayed outside the Git working tree.
- On both PostgreSQL versions, `AgentTaskLedgerPostgresSmoke` passed 12 ledger and 7 outbox cases. `AgentDispatchEvidencePostgresSmoke` passed 12 existing and 6 new cases. New coverage includes missing or mismatched evidence, audit rollback with a retained receipt, recovery through a fresh ledger instance, 16 concurrent confirmations, identical result replay and late evidence on UNKNOWN.
- Flyway applied all 124 migrations to a fresh schema and migrated a V85 fixture schema through V124. The Spring application context started successfully against the disposable database.
- The standalone task state machine, request intent, trigger delivery and evidence boundary suites passed 36/36, 15/15, 35/35 and 15/15 respectively. GitHub transport in these suites was synthetic.

## Reproduce

Use the local-only database configuration and opt-in variables documented in [JAVA-03A](MEDIAOS_JAVA_03A_TRANSACTIONAL_OUTBOX_20261206.md) and [JAVA-03C](MEDIAOS_JAVA_03C_DISPATCH_EVIDENCE_20261206.md). Set `CI_POSTGRES_URL=jdbc:postgresql://localhost:5432/media_os` for the main Maven suite. Run from `backend` with genuine private artifacts and a trusted pin manifest outside Git:

```sh
mvn -B "-DargLine=-javaagent:$MOCKITO_JAR" \
  -Dmediaos.requirePrivateFixtures=true "-Dmediaos.privateFixtureDir=$PRIVATE_FIXTURE_DIR" test

classes="target/classes:target/test-classes:$POSTGRES_JDBC_JAR"
migrations=src/main/resources/db/migration
java -cp "$classes" com.architecturalthinking.mediaos.orchestration.AgentTaskLedgerPostgresSmoke \
  "$migrations/V122__agent_task_ledger.sql" "$migrations/V123__agent_dispatch_intent.sql"
java -cp "$classes" com.architecturalthinking.mediaos.orchestration.AgentDispatchEvidencePostgresSmoke \
  "$migrations/V122__agent_task_ledger.sql" "$migrations/V123__agent_dispatch_intent.sql" \
  "$migrations/V124__agent_dispatch_evidence.sql"
```

JAVA-01 and JAVA-02 meet the current roadmap acceptance checks. JAVA-03 remains partial pending authenticated authorization, verified private input, the scoped transport and bounded queue. JAVA-04 result artifact verification and reconciliation, JAVA-05 correction history, JAVA-06 integration and the separately approved JAVA-07 pilot remain pending.
