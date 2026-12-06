# MediaOS Automation — Implementation Roadmap & Progress Register

**Created / last verified:** 2026-12-06  
**Scope:** concept-to-release automation, creator-directed and agent-executed.  
**Authority:** implementation breakdown of the existing [Director-LOCKED Roadmap v1](MEDIAOS_ROADMAP_V1_DIRECTOR_LOCK_20261102.md), not a replacement or amendment of its ten approved stages, the approval gates, production constitution, or existing episode locks. The 34 work items are a planning decomposition, not an estimate of effort.  
**Working branch at creation:** `feature/agent-task-state-machine-java-02a`, code baseline `1e8c010cc87f90672faee8414dec8f5a9ee9f978`.  
**Current implementation branch:** `feature/agent-result-ingestion-java-04a`, tested source commit `d7c6f467cb3b8a82b234eeccfcfef6f61084e23e`.
**Current candidate source:** `9576ac42346ba489765eb9a7edda37f16f32e50b` (automatic private producer, scoped work read, Concept Studio import/UI candidate; standalone JDK and TSX checks).  
**Immediate next work:** verify the new JAVA-04D source and all outstanding JAVA-04 tests on the authorized disposable local Maven/PostgreSQL runner, clean/V85 upgrade Flyway through V129, Spring HTTP authentication and frontend project build/browser checks. Connect actual external agent execution handler and approved scoped credential delivery, then a separately approved live pilot. See [JAVA-04D](MEDIAOS_JAVA_04D_PRIVATE_PRODUCER_CONCEPT_STUDIO_20261206.md).

## Status meanings

- PILOT_VERIFIED — demonstrated in a scoped experiment; not deployed, not production acceptance.
- IMPLEMENTED_PARTIAL — code exists but some required verification is missing.
- IN_PROGRESS — work started; list concrete evidence and remaining work.
- BLOCKED — identify the blocker, owner/next action, and evidence.
- PLANNED — not implemented or independently verified for this roadmap item.
- VERIFIED — all item-specific acceptance checks actually executed successfully at recorded source revision.
- DEPLOYED — separately authorized deployment verified at exact source; never inferred from tests.
- DIRECTOR_ACCEPTED — explicit Director acceptance of the applicable result. Never inferred from automated QA.

A row is complete only to its stated scope. Existing platform capabilities can be reused after checking their actual state; PLANNED does not assert that every underlying component is absent.

## Snapshot

7/34 verified or pilot-verified (20.6%; five pilot-scope and two verified implementation items), 3/34 partially implemented (8.8%; 08–10), and 24/34 planned (70.6%). Work started or verified: 10/34 (29.4%). These are equal-weight counts. The JAVA-04A checkpoint passed the local Maven suite, all four private fixture validations, Flyway through V125, and both pre-existing PostgreSQL harnesses. See the latest [project state](../../PROJECT_STATE.md) for commands, scope and remaining checks.

## Milestone 1 — Specialized Agent Foundation

| ID | Work item | Status | Definition of done / evidence |
|---|---|---|---|
| 01 | Private production knowledge base | PILOT_VERIFIED | Scoped private knowledge read in the bridge pilot; verify visibility and version pins on each live request. |
| 02 | Bidirectional GitHub communication bridge | PILOT_VERIFIED | Opened-event trigger, verified private result and safe public receipt demonstrated; production transport and concurrent delivery remain open. |
| 03 | Specialized concept knowledge packages | PILOT_VERIFIED | Concept architect and independent QA profiles demonstrated; other role packs require separate implementation and verification. |
| 04 | Independent concept generation and QA | PILOT_VERIFIED | TEST-006 and TEST-007 demonstrated three alternatives and independent advisory QA. |
| 05 | Targeted revision, journal and re-evaluation | PILOT_VERIFIED | TEST-008 and TEST-009 demonstrated revision lineage and independent review, including detection of remaining issues. Editorial approval and rule activation are not implied. |

## Milestone 2 — Java Production Orchestrator

| ID | Work item | Status | Definition of done / evidence |
|---|---|---|---|
| 06 | JAVA-01 Deterministic validation | VERIFIED | Actual ConceptContract and chain validators passed Maven/JUnit and the exact four private fixtures. Git blob identities and SHA-256 verified locally. See [JAVA-03D verification](MEDIAOS_JAVA_03D_RECEIPT_BACKED_LEDGER_20261206.md). |
| 07 | JAVA-02 Task ledger and state machine | VERIFIED | PostgreSQL ledger suite 12/12 passed on 17.7 and 18.1, including concurrent replay, one durable claim winner, fresh ledger recovery, uniqueness and rollback. State machine smoke 36/36 passed. Clean Flyway, V85 upgrade and Spring application startup passed. |
| 08 | JAVA-03 Request producer and transactional outbox | IMPLEMENTED_PARTIAL | V123 outbox 7/7, V124 evidence 12/12, and [receipt-backed ledger](MEDIAOS_JAVA_03D_RECEIPT_BACKED_LEDGER_20261206.md) 6/6 passed on PostgreSQL 17.7 and 18.1. JAVA-03B synthetic trigger checks 35/35 passed. [JAVA-03E](MEDIAOS_JAVA_03E_AUTHORIZATION_AND_PRIVATE_INPUT_20261206.md) adds Director-bound authorization and a scoped private GitHub reader. [JAVA-03F](MEDIAOS_JAVA_03F_GITHUB_TRIGGER_TRANSPORT_20261206.md) adds the scoped public trigger adapter. [JAVA-04C](MEDIAOS_JAVA_04C_DIRECTOR_DISPATCH_RUNTIME_20261206.md) adds an audited Director API, V127 durable manifest authorization and bounded dispatch worker candidate; 34/34 JDK-only scheduling/lineage checks passed. [JAVA-04D](MEDIAOS_JAVA_04D_PRIVATE_PRODUCER_CONCEPT_STUDIO_20261206.md) adds automatic private create-only request staging and receipt-bound per-request work read candidate. Actual Maven/PostgreSQL/HTTP runtime verification, external agent execution handler, scoped credential delivery and separately approved activation remain open. |
| 09 | JAVA-04 Result processor and reconciliation | IMPLEMENTED_PARTIAL | V125 pins the private result scope and records conflicting evidence. The internal processor uses a receipt-backed task and verifies result identity, bytes and contract; five PostgreSQL cases and simulated GitHub reader checks passed. Positive four-operation ingestion test and invalid-metadata regression have been added to the source; execution on real local PostgreSQL is pending. [JAVA-04B](MEDIAOS_JAVA_04B_SCOPED_RESULT_WAKEUP_20261206.md) adds a default-off scoped result wake-up and bounded verification, with 29/29 JDK-only route checks. JAVA-04C adds scheduled read-only receipt recovery, lost-wake-up result polling sharing the verifier slot and Director result readback. JAVA-04D binds generated topic to the manifest and adds receipt-bound work read. Spring/HTTP/PostgreSQL verification, external agent handler and separately approved live run remain open. |
| 10 | JAVA-05/06/07 Correction history, Concept Studio integration and pilot | IMPLEMENTED_PARTIAL | [JAVA-04D](MEDIAOS_JAVA_04D_PRIVATE_PRODUCER_CONCEPT_STUDIO_20261206.md) adds integrated four-operation Director UI/status/preview and explicit final immutable draft import (V129), with 13/13 JDK-independent request ID helper checks and TSX transpile. Full frontend/DB/HTTP tests, external agent execution, correction history/learning and actual no-manual-handoff pilot remain open. No production approval inferred. |

## Milestone 3 — Content Intelligence

| ID | Work item | Status | Definition of done |
|---|---|---|---|
| 11 | Topic intelligence and research agent | PLANNED | Scoped role packages, candidate topics and traceable research; no invented audience metrics or facts. |
| 12 | Truth Map and source verification | PLANNED | Verified claims separated from assumptions and open questions; source/version provenance and technical QA. |
| 13 | Storytelling and minute-level Value Map | PLANNED | Meaningful new architectural insight every minute, distinct causal narrative, opening review and three Aha Moments. |
| 14 | Script agent and Director approval | PLANNED | English narration and versioned SHOT structure grounded in approved truth; explicit applicable story/script gate. |

## Milestone 4 — Visual Intelligence

| ID | Work item | Status | Definition of done |
|---|---|---|---|
| 15 | Visual Director knowledge package | PLANNED | Exact applicable visual policy and approved asset scope loaded; independent review and no policy conflicts. |
| 16 | Episode and SHOT visual passes | PLANNED | Episode, SHOT and component consistency plans; real Director selection before implementation. |
| 17 | Component intelligence and registry | PLANNED | Evidence-backed REUSE/EXTEND/NEW, immutable versions and dependency graph; no protected asset edits. |
| 18 | SceneSpec and Remotion agent | PLANNED | Typed SceneSpec, permitted episode-local changes, existing component system, actual approved voice alignment before final timing/render. |
| 19 | Visual regression and continuity QA | PLANNED | Actual MP4 QA for text fit/dwell, overlap, path motion, camera, moving seams and source/voice continuity; explicit review. |

## Milestone 5 — Voice Intelligence

| ID | Work item | Status | Definition of done |
|---|---|---|---|
| 20 | Voice direction and pronunciation | PLANNED | Scoped voice knowledge, approved dictionary, direction and exact narration revision. |
| 21 | Controlled voice generation and Take approval | PLANNED | Existing voice system reused; Slow Natural first Take, separate explicit spend consent, preserved Takes and Director audio review. |
| 22 | Actual word-level alignment | PLANNED | Real alignment provenance from approved Take; no inferred timestamps or regeneration to repair alignment. |
| 23 | Voice-to-visual synchronization QA | PLANNED | Verified HEAR-to-SEE cues, measured audio and scene timing, approved Take preserved. |

## Milestone 6 — Persistent Learning Engine

| ID | Work item | Status | Definition of done |
|---|---|---|---|
| 24 | Director feedback and persistent correction history | PLANNED | Structured feedback, immutable original and revision, actor, evidence, scope, changed fields and QA outcome. Reuse initial ledger from 10. |
| 25 | Dependency impact analysis | PLANNED | Detect affected narration/voice/scene/asset/Short/seam references and cross-field inconsistencies; review affected descendants without silent locked-artifact changes. |
| 26 | Learning extraction and independent rule QA | PLANNED | Candidate lessons derived from actual evidence; independent QA, scoped applicability and regression check; no automatic global promotion. |
| 27 | Versioned knowledge promotion and regression prevention | PLANNED | Explicit Director approval, versioned rule bundle, rollback and proven loading/checking in a later task. |

## Milestone 7 — Unified Director Studio

| ID | Work item | Status | Definition of done |
|---|---|---|---|
| 28 | Unified production dashboard | PLANNED | Actual stage/task status, elapsed time, verified artifacts, blocker/recovery controls and cost evidence. |
| 29 | Visual, script and voice review console | PLANNED | Existing review interfaces integrated; previews, targeted feedback and preserved originals. |
| 30 | Version comparison, approvals and production controls | PLANNED | Authenticated Director choices, diffs, rollback, protected objects, explicit spend and all applicable G01–G05 gates. |

## Milestone 8 — Production and Release

| ID | Work item | Status | Definition of done |
|---|---|---|---|
| 31 | Full episode assembly and master QA | PLANNED | Ordered approved SHOTs, verified bytes and exact duration/continuity; immutable master and WIP separate; authenticated playback. |
| 32 | Native Shorts and publishing package | PLANNED | At least three distinct native 9:16 Shorts (paradox/mechanism/trade-off), previews, truthful title/thumbnail options and release QA. |
| 33 | End-to-end production pilot | PLANNED | Real new episode from MediaOS topic through approved story, visuals, voice, shared-worker rendering, master and release package; separate required authorizations. |
| 34 | Reliability, recovery and final acceptance | PLANNED | Crash/retry/concurrency/permission/rollback tests, observed costs and capacity, subsequent episode reuses approved learning, Director accepts actual output. |

## Incremental delivery targets

- Automation V1.0: items 01–10, with initial correction history and minimum regression safeguards.
- Automation V1.1: items 11–14.
- Automation V1.2: items 15–23, with actual voice alignment dependency before timing/render and protected continuity.
- Automation V2.0: items 24–34; implement shared feedback/safety primitives earlier when required. Releases are implementation targets, not date promises or new authorization.

## Mandatory update discipline

At the start of **every implementation session**, read this register at the actual target branch and recheck source evidence, current branch/commit and relevant gates. Do not rely on stale chat summaries. At the end of **each completed implementation step or meaningful partial milestone**, update its row, snapshot totals and the append-only progress log below, in the same authorized branch/commit sequence. Update `PROJECT_STATE.md` at verified milestones and link the relevant handoff. Record exact date (and time if actually known), status, tested commit, test command and actual result including skipped/not-run checks, evidence link, remaining blocker and next step. Do not erase history or mark a step VERIFIED merely because code was written or a task returned SUCCESS. For failed or blocked attempts, record evidence and the recovery path too. Do not auto-modify approved roadmap priorities, protected production assets, or global learning rules. Carry this register forward when creating subsequent implementation branches; recheck it before any handoff. In every user-facing implementation progress response, show verified-scope items / all 34 and percent, partial items / all 34 and percent, and started-or-verified coverage; explain that these are equal-weight roadmap counts rather than measured product readiness. Do not assign arbitrary fractional credit to partially implemented tasks or inflate progress without actual acceptance evidence. Updates happen during authorized implementation work, not via a continuously running background process.

**Privacy:** this repository is public. Store only safe technical metadata and links to public handoffs; no private fixture content, private pin manifests, secrets, prompts, concepts, unpublished scripts, private QA text, analytics or media. Keep detailed private evidence in its authorized private location. Preserve all existing Director locks. No merge/deploy, production DB mutation, paid TTS/render/AI API, new Railway infrastructure or GitHub Actions without applicable separate authorization; existing three normal services and lean storage policy remain binding.

## Append-only progress log

| Date | Item | Status | Evidence / remaining work |
|---|---|---|---|
| 2026-12-06 | 01–05 | PILOT_VERIFIED | TEST-006–009 communication/QA/revision experiment history; report delivery is not editorial approval or Java execution. |
| 2026-12-06 | 06 / JAVA-01 | IMPLEMENTED_PARTIAL | [JAVA-01 handoff](MEDIAOS_JAVA_01_VALIDATION_FOUNDATION_20261206.md), branch commit 67df10a8e127cce6f140f2a83114edf21696ac31. Recorded 7 JDK checks; Maven, dependencies and actual private fixture validation remain blocked/not run. |
| 2026-12-06 | 07 / JAVA-02A | IMPLEMENTED_PARTIAL | [JAVA-02A handoff](MEDIAOS_JAVA_02A_TASK_STATE_MACHINE_20261206.md), branch commit 1e8c010cc87f90672faee8414dec8f5a9ee9f978. Recorded 36 JDK checks incl. in-memory CAS. No durable DB ledger or database concurrency evidence. |
| 2026-12-06 | Roadmap register | CREATED | Director requested GitHub-based step tracking and updates after completion. Documentation only on isolated branch. Existing test results are recorded from handoffs, not rerun by this documentation change. NEXT: JAVA-01 test runner + JAVA-02B isolated ledger. |
| 2026-12-06 | 07 / JAVA-02B | IMPLEMENTED_PARTIAL | [JAVA-02B handoff](MEDIAOS_JAVA_02B_TASK_LEDGER_20261206.md), source commit a03696565c98ba05737aba60c61d20df332179f2. Exact JDK compilation PASS; 36 lifecycle checks rerun PASS (not DB evidence). PostgreSQL smoke harness compiled; guard exit 2 NOT RUN. Twelve DB scenarios and full Flyway chain remain unexecuted; JAVA-01 Maven gate also open. Roadmap: 14.7% pilot-verified, 5.9% partial, 79.4% planned; 20.6% started-or-verified. NEXT: real local DB/Maven verification, then JAVA-03. |
| 2026-12-06 | 08 / JAVA-03A | IMPLEMENTED_PARTIAL | [JAVA-03A handoff](MEDIAOS_JAVA_03A_TRANSACTIONAL_OUTBOX_20261206.md), source commit 8900c83e2866136c763ad05066ad496d5cf10988. JDK 21 compile PASS with warnings as errors; 15/15 request checks + 36/36 lifecycle rerun PASS; DB harness guard exit 2 NOT RUN. V122/V123 combined 19 DB checks and full Flyway chain not executed. No remote dispatch. Roadmap: 14.7% pilot-verified, 8.8% partial, 76.5% planned; 23.5% started-or-verified. NEXT: JAVA-03B transport contract with synthetic adapter; close Maven/DB gates. |
| 2026-12-06 | 08 / JAVA-03B | IMPLEMENTED_PARTIAL | [JAVA-03B handoff](MEDIAOS_JAVA_03B_TRIGGER_DELIVERY_20261206.md), source commit 76bfd97c8618de5c2bc1b6e417a1f58a0f365e08. JDK 21 compile PASS with warnings as errors; 35/35 synthetic delivery/reconciliation checks PASS, one simulated create among 32 in-memory contenders. No live adapter, durable permit, persistent receipt or actual agent trigger. Previous Maven/private fixture and 19 DB/Flyway gates NOT RUN. Roadmap: 14.7% pilot-verified, 8.8% partial, 76.5% planned; 23.5% started-or-verified. NEXT: JAVA-03C durable permit and receipt binding; close verification gates. |
| 2026-12-06 | 08 / JAVA-03C | IMPLEMENTED_PARTIAL | [JAVA-03C handoff](MEDIAOS_JAVA_03C_DISPATCH_EVIDENCE_20261206.md), source commit 2884305a2c49f43481d1130849fb848f18246a4f. JDK21 compile PASS with warnings as errors; 15/15 boundary + 35/35 delivery rerun PASS. V124 and 12 DB scenarios added, guarded harness exit 2 NOT RUN. Total 31 DB scenarios, full Flyway and JAVA-01 Maven/private fixture gate unexecuted. Receipt-to-ledger transition, real authority and live adapter remain open. 14.7% pilot-verified, 8.8% partial, 76.5% planned; 23.5% started-or-verified. NEXT: actual isolated runner, receipt integration, then remaining Java steps. |
| 2026-12-06 | 06–08 / JAVA-03D | 06–07 VERIFIED, 08 IMPLEMENTED_PARTIAL | [Verification handoff](MEDIAOS_JAVA_03D_RECEIPT_BACKED_LEDGER_20261206.md), source a27a51d5df767cda5536fcddf04790636e47b3e9. Full Maven suite 411 passed, 3 skipped (two passed separately on PostgreSQL 18.1). Four original private fixture artifacts validated. Flyway V1–V124, V85 upgrade and application startup passed. 31 prior and 6 new real PostgreSQL scenarios passed on 17.7 and 18.1. Fixed concurrent duplicate-key replay. Receipt-backed dispatch and result transitions pass concurrency, rollback and late evidence recovery. Next: authorization and pin verification, then scoped transport and JAVA-04. |
| 2026-12-06 | 08 / JAVA-03E | IMPLEMENTED_PARTIAL | [Authorization and private input handoff](MEDIAOS_JAVA_03E_AUTHORIZATION_AND_PRIVATE_INPUT_20261206.md), source b83765e3921c8526a4aed73ca912e7061802eed6. 11 new JUnit checks passed. PostgreSQL 18.1 rerun: 37/37 orchestration cases. Full Maven suite 422 passed, 3 skipped, two of which passed separately with the local IPv4 URL. Private reader protocol used simulated GitHub responses. No Java runtime credential or live dispatch. |
| 2026-12-06 | 08 / JAVA-03F | IMPLEMENTED_PARTIAL | [GitHub trigger transport handoff](MEDIAOS_JAVA_03F_GITHUB_TRIGGER_TRANSPORT_20261206.md), source 4aa3365a658e6fb148b5c1a2f108002d7b2f7903. Seven new transport tests passed against simulated GitHub. PostgreSQL 18.1 rerun: 37/37 orchestration cases. Full Maven suite: 429 passed, 3 skipped, two of which passed separately with the local IPv4 URL. No live trigger, runtime credential, merge, or deployment. |
| 2026-12-06 | 09 / JAVA-04A | IMPLEMENTED_PARTIAL | Source `d7c6f467cb3b8a82b234eeccfcfef6f61084e23e`. Local PostgreSQL 18.1 and JDK 21 Maven verification: 435 passed, 0 failures/errors, 3 skipped; both IPv4-only cases passed separately. All four private fixtures validated. Five new ingestion PostgreSQL tests, seven GitHub private reader tests with synthetic responses and 37 pre-existing PostgreSQL harness cases passed. Clean V1–V125 migration and Spring startup passed. Verified or pilot-verified 7/34 (20.6%), partial 2/34 (5.9%), started or verified 9/34 (26.5%). Next is positive four-operation ingestion coverage, then default-off runtime wiring. |
| 2026-12-06 | 09 / JAVA-04A continuation | IMPLEMENTED_PARTIAL | Source `3d7324dc8dcfa1e3dbdddabc785ac5f56972f398` (preceding test commit `72e23587ac48d33f2bd2b0762c4f298eafe769f9`). Extracted the existing synthetic contract-chain builder into a shared test fixture; added a positive four-operation PostgreSQL integration test with exact prior Git commit/blob/SHA-256, revision and request/batch/fence binding, all predecessor reads, duplicate wake-ups after ledger restart and eight expected result audits. Added a narrow processor fix for ConceptContract HTTP 400 and a rejection/replay regression test. Source committed and separately read back; new Maven compilation, unit/DB tests and Spring/Flyway verification NOT RUN (current container has JDK 21.0.12.1, no Maven/PostgreSQL/Docker/dependency jars; direct GitHub DNS fails). Prior checkpoint evidence remains historical. No runtime credential, live trigger, merge, deployment, paid operation or Actions run requested. Verified or pilot-verified 7/34 (20.6%), partial 2/34 (5.9%), started or verified 9/34 (26.5%). |
| 2026-12-06 | 09 / JAVA-04B | IMPLEMENTED_PARTIAL | [Scoped wake-up candidate](MEDIAOS_JAVA_04B_SCOPED_RESULT_WAKEUP_20261206.md). Source `5a39afa44c2a16cc94fc79d4e08666f6a6418b58` (runtime candidate `ab4ee1bf34b67c7b8f15ad99ddeda8f4bf15f4fa`). Added default-off `POST /api/v1/worker/agent-results/{requestId}/wake-up`, dedicated signal-only service-scoped workload credential, bounded one-at-a-time verification (HTTP 429 on contention), and V126 credential-scope migration. Controller receives only request ID; processor retrieves exact persisted receipt, expected scope and private result bytes. Existing global preflight recognizes the verified workload continuation; no new creative operation or dispatch authority. Added context, controller, route, HTTP auth and preflight tests. Exact GitHub `WorkloadRoute.java` blob `eff98d8ff2647882dd8fa1e7ce9b371f8ee9c125` compiled with JDK21 `javac --release 21 -Xlint:all -Werror`; standalone 29/29 route checks PASS. New Maven/JUnit, actual PostgreSQL V126/Flyway, four-operation ingestion and normal HTTP integration tests NOT RUN (runner unavailable). No live credentials, activation, merge, deployment, paid operations or GitHub Actions invoked. This is a result-receiver candidate, not an automatic dispatch worker or full API-to-agent workflow. Verified or pilot-verified 7/34 (20.6%), partial 2/34 (5.9%), started or verified 9/34 (26.5%). |
| 2026-12-06 | 08–09 / JAVA-04C | IMPLEMENTED_PARTIAL | [Director dispatch runtime candidate](MEDIAOS_JAVA_04C_DIRECTOR_DISPATCH_RUNTIME_20261206.md). Source `1bed9e81ca9f24393efbe607ec3ebd3846667cda`, tree `084050ee85a8aafa3d5bbbe1fe9eb1cb7170d2e2`. Added default-off audited Director admission/status/verified-result API, V127 durable authorization and manifest pins, exact per-request private branch reader and manifest validation, bounded dispatch scheduler and read-only recovery, and regression tests. Private producer and live agent handler are not connected: every operation currently requires a staged private request branch with the exact manifest. JDK21 exact four Git blobs compiled with warnings as errors; 34/34 standalone scheduling/lineage assertions passed. New Spring/Maven, PostgreSQL, full Flyway V126–V127, four-operation processor, HTTP authorization and scheduler integration tests NOT RUN (runner unavailable). No live activation, credentials, production DB mutation, paid operations, merge, deploy, publish or agent PR creation. This is JAVA-03/04 runtime continuation, not JAVA-05 correction history completion. Verified or pilot-verified 7/34 (20.6%), partial 2/34 (5.9%), started or verified 9/34 (26.5%). |
| 2026-12-06 | 08–10 / JAVA-04D | IMPLEMENTED_PARTIAL | [Automatic private producer and Concept Studio candidate](MEDIAOS_JAVA_04D_PRIVATE_PRODUCER_CONCEPT_STUDIO_20261206.md). Source `9576ac42346ba489765eb9a7edda37f16f32e50b`, tree `0a05db835701c1b6e69151f44e39b0162db5cd6a`. Added default-off automatic private manifest encoding/staging, create-only GitHub private transport with repository identity and pre-ref commit/diff/byte readback, audited Director admission/replay, receipt-bound per-request agent work read API (V128), generation topic binding, Director task/run list, and existing Concept Studio UI/status/verified preview/final draft import with immutable provenance (V129). Final pilot import requires all four current receipt-backed results and PASS_ADVISORY reevaluation; Director episode approval remains separate and rechecks conflicts. Local exact Git WorkloadRoute blob compiled with JDK21 and 29/29 route assertions passed; exact ConceptAgentRunPanel TSX transpiled with TypeScript 5.8.3 and 13/13 deterministic request-ID helper assertions passed in Node22. Full Maven/Spring/PostgreSQL/Flyway V126–V129, frontend typecheck/build/browser tests and new integration tests NOT RUN (runner/dependencies unavailable; Maven/psql/docker exit 127, GitHub/Maven DNS exit 2). External agent event consumer/model execution and secure credential delivery are NOT connected or activated. No real private writes, agent PR, paid calls, merge, deploy, publish, locked material modification or new infrastructure. Verified or pilot-verified 7/34 (20.6%), partial 3/34 (8.8%), started or verified 10/34 (29.4%). |
