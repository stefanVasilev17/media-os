# JAVA-01 — deterministic validation foundation
Status: implemented candidate on isolated feature branch; full compilation and Maven tests NOT RUN. No runtime integration, approval, migration, production mutation or deploy.
Base: feature/concept-studio-v1 at 414a50a8931aac343bdb6322b6341599a891a916. Existing ConceptContract, controllers, service, V121 and production-job schema are unchanged. Existing feature remains default OFF.

## Implementation
- AgentArtifactPin: caller-supplied trusted repository/commit/path/blob; exact Git blob byte verification, independently computed SHA-256, 256 KiB cap and restrictive path grammar.
- AgentResultContract: pure Java/Jackson stage-prefix or complete-chain validation, invokes original ConceptContract.validateBatch for both original and revised payload. Strict duplicate JSON keys/trailing tokens, bounded metadata, exact envelope, pinned lineage, rubric arithmetic, finding paths/coverage, journal dispositions and full semantic diff coverage, learning reviews, source records and research gaps. No network, DB, authorization, workflow state or approval side effects.
- Pilot-specific constraints: one ENTRY/BRIDGE/DEPTH, twelve beats, fixed original sources/scores, V1->V2, NOT_RUN in agent-reported receipts, six original citations in actual fixture but dynamic source count; additional source checks or revisions require explicit contract evolution. Original Java execution is distinct from agent-reported validation status.
- The validator verifies structural identity, not source truth or semantic adequacy of the correction. A journal entry can still justify an inappropriate edit; independent QA and impact analysis are separate gates. Repository privacy/ancestry, trusted pin acquisition, authentication and permissions must be checked by future transport/orchestrator. Git SHA-1 blob identity is not a standalone security authorization. Store independently computed SHA-256 with future trusted metadata.
- Three test classes: synthetic chain positive/negative tests, artifact pin tests, opt-in private chain test. No real private content or pin manifest committed.

## Reproduce with Java 21 and Maven
From backend:
```
mvn -Dtest=ConceptContractTest,AgentArtifactPinTest,AgentResultContractTest test
```
For the real immutable pilot, separately retrieve exact raw bytes of each four artifacts from the approved private repository at its trusted commit. Do not copy/paste or normalize newlines. Store TEST-006.json, TEST-007.json, TEST-008.json, TEST-009.json and pins.json in a private directory OUTSIDE any Git working tree. Supply pins from trusted Git metadata, not from claims in the JSON itself. Manifest shape: policy object with knowledgeCommit, contractCommit, packCommit; artifacts object with original, review, revision, reevaluation, each with repository, commit, path, blob. Run only on an authorized offline/local runner with dependencies available:
```
mvn -Dtest=PrivateAgentFixtureTest -Dmediaos.requirePrivateFixtures=true -Dmediaos.privateFixtureDir=/absolute/private/fixtures test
```
Without explicit fixture directory, the opt-in test is skipped, not passed. With requirePrivateFixtures true, missing fixtures fail. No Spring application context or PostgreSQL needed. Do not commit fixtures, manifest, credentials, or private logs.

## Actual execution evidence (2026-12-06)
Local OpenJDK/javac 21.0.12.1. Compiled the exact AgentArtifactPin source (verified Git blob 2bcf977b703cc9e6a3caa0007944be5d8fdbc0dd) with javac and executed seven synthetic JDK-only smoke checks: Git blob + SHA-256 matched independent git hash-object and sha256sum; tampered bytes, empty bytes, over-limit bytes, traversal path, malformed commit and malformed blob rejected. 7 checks passed, NOT JUnit execution. Maven command unavailable (exit 127); no Jackson/Spring/JUnit dependency jars found; Maven Central DNS resolution failed. No full AgentResultContract compilation, original ConceptContract runtime check, private fixture test or JUnit tests executed. Read-only GitHub connector verified actual four artifact identities and envelope keys; not a Java test.
No GitHub Actions triggered intentionally: do not open a PR or push to the original feature branch under the current no-Actions rule. No paid runners or Railway resources used. Next: execute the above tests on authorized Java21/Maven runner, fix actual failures, validate real fixture chain, then review and proceed to task ledger. No claim of production readiness.
