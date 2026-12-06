# MediaOS — Product-First Delivery Strategy v1.0

**Status:** DIRECTOR APPROVED — 2026-12-07 Europe/Sofia; implementation is gated.
**Exact approval baseline:** e9bec0d3e420ea27fe2861892ddf141944b8e15a, tree 518e32e8bd4b4ad89a982514b35c673a7a1c0273.
**Working branch:** feature/product-first-delivery.
**Authority:** additive delivery prioritization under [Director-LOCKED Roadmap v1](MEDIAOS_ROADMAP_V1_DIRECTOR_LOCK_20261102.md) and [34-item automation register](MEDIAOS_AUTOMATION_IMPLEMENTATION_ROADMAP.md). Does not replace or amend the ten locked stages, original definitions of done, protected artifacts or mandatory production policies.
**Work transport:** DEFERRED / NOT VERIFIED. No automatic dispatch or live agent execution.
**Production authority:** no deployment, merge, CI execution, paid operations, automation or new infrastructure granted.

## 1. Mission and delivery rules

Produce one complete real Architectural Thinking episode through MediaOS, from approved concept through Research, Script, native Remotion, approved voice, ordered master, three native Shorts and final Director acceptance. Reuse the existing Java/React/PostgreSQL platform, approved Remotion components and existing shared worker/storage. Supervised structured copy/import handoffs are acceptable for MVP: explicit role instructions, exact versioned inputs and results, deterministic validation, honest offline/unattested provenance and separate human editorial approval. They do not prove authenticated execution or independent QA identity. No parallel frameworks or external manual editing pipeline.

Feature expansion of Concept Studio stops at JAVA-05I. Only confirmed blocking defect repairs are in scope. Formal freeze follows successful integrated acceptance; until then no new feature expansion is authorized. Do not start Delivery 02 if the required runner is unavailable or mandatory Delivery 01 tests fail. No scope expansion while blocked.

Reuse before build; one delivery has one business outcome; finish acceptance before expanding; no speculative infrastructure; no estimated verification credit. Optional future ideas enter backlog. A scoped manual workflow cannot close an original roadmap row requiring live automated execution.

## 2. Baseline and known production gap

JAVA-05G verified isolated review-only workflow on repaired parent, not the current JAVA-05H candidate. The archived prior evidence is recorded in [JAVA-05G report](MEDIAOS_JAVA_05G_ISOLATED_VERIFICATION_20261206.md). JAVA-05H has 33/33 exact JDK-only decision checks and prepared V134, PostgreSQL, frontend and HTTP acceptance; full runtime NOT RUN. See [JAVA-05H report](MEDIAOS_JAVA_05H_DIRECTOR_ACCEPTANCE_20261206.md).

Existing reusable paths: EpisodeWorkspaceService, EpisodePreparationPage, ProductionMemoryService, RemotionReusableAssetRegistry, EpisodePackageVoiceStudioService, EpisodePackageVoiceReadinessService, ElevenLabsForcedAlignmentService, EpisodeFactoryRenderCoordinator, approved Remotion components and existing shared worker. PROJECT_STATE.md records historical actual voice, native MP4, object storage playback and EP003 ordered cumulative assembly. These are historical scoped capabilities, not proof of a universal new-episode pipeline or current live service health.

Concrete source-level compatibility gap at baseline: EpisodeFactoryRenderCoordinator.approveFinal queries remotion_render with video_data is not null. That legacy requirement is incompatible with new object-storage-only media and must be investigated and corrected on the authorized future delivery path; do not use database binary fallback or remove byte/hash QA. Also verify the legacy master size message, master/Shorts readers, storage admission, TTL and no new binary writes end to end. No source changes in this strategy commit.

## 3. Full 34-item mapping

Official status is copied from the exact parent. REUSE means reuse existing evidence at its demonstrated scope. MVP / V2 splits only implementation priority, not the original completion criteria. Deferred items remain in the official register.

| ID | Original work item | Original status | Priority | Delivery | Required MVP scope / deferred remainder |
|---|---|---|---|---|---|
| 01 | Private production knowledge base | PILOT_VERIFIED | REUSE | 01–06 | Reuse pinned knowledge; validate visibility and versions for each scoped request. |
| 02 | Bidirectional GitHub communication bridge | PILOT_VERIFIED | DEFERRED | Later V2 | Preserve pilot evidence and trust boundaries; live bridge not required for supervised MVP. |
| 03 | Specialized concept knowledge packages | PILOT_VERIFIED | REUSE | 01–03 | Reuse concept profiles; scope the editorial and visual roles to actual episode work. |
| 04 | Independent concept generation and QA | PILOT_VERIFIED | REUSE | 01 | Retain concept alternatives and advisory QA; no independent agent identity claim from offline evidence. |
| 05 | Targeted revision, journal and re-evaluation | PILOT_VERIFIED | REUSE | 01,04 | Use targeted correction and review; no automatic global promotion. |
| 06 | JAVA-01 Deterministic validation | VERIFIED | REUSE | 01–06 | Reuse deterministic validators and extend only for required new stage contracts. |
| 07 | JAVA-02 Task ledger and state machine | VERIFIED | REUSE | 01–06 | Reuse durable ledger where required; do not rebuild transport. |
| 08 | JAVA-03 Request producer and transactional outbox | IMPLEMENTED_PARTIAL | DEFERRED | Later V2 | Automatic request delivery and durable live execution remain deferred; preserve existing authorization. |
| 09 | JAVA-04 Result processor and reconciliation | IMPLEMENTED_PARTIAL | DEFERRED | Later V2 | Live ingestion and reconciliation remain deferred; retain existing checks and manual validated import. |
| 10 | JAVA-05/06/07 Correction history, Concept Studio integration and pilot | IMPLEMENTED_PARTIAL | MVP / DEFERRED | 01 | Finish JAVA-05I; freeze features; retain no-manual-handoff pilot as unmet original criterion. |
| 11 | Topic intelligence and research agent | PLANNED | MVP | 02 | One source-grounded episode research package and manually supervised role handoff; broad trend automation later. |
| 12 | Truth Map and source verification | PLANNED | MVP | 02 | Claim-level sources, assumptions, uncertainties, version pins and technical review. |
| 13 | Storytelling and minute-level Value Map | PLANNED | MVP | 02 | Causal story, minute-level Value Map, opening review and distinct Aha Moments. |
| 14 | Script agent and Director approval | PLANNED | MVP | 02 | Versioned English narration, SHOT structure and exact Director script approval. |
| 15 | Visual Director knowledge package | PLANNED | MVP | 03 | Load applicable visual policies and approved assets; scoped visual role package. |
| 16 | Episode and SHOT visual passes | PLANNED | MVP | 03 | Episode/SHOT visual passes with actual Director choice. |
| 17 | Component intelligence and registry | PLANNED | MVP / V2 | 03 | Existing approved registry plus required REUSE/EXTEND/NEW and dependency pins; universal component intelligence later. |
| 18 | SceneSpec and Remotion agent | PLANNED | MVP | 03,04 | Typed SceneSpec, permitted episode-local changes and actual voice-aligned timing. |
| 19 | Visual regression and continuity QA | PLANNED | MVP | 04 | Actual decoded MP4 QA and continuous motion/seams, readable text and precise request paths. |
| 20 | Voice direction and pronunciation | PLANNED | MVP | 03 | Existing voice direction/pronunciation and exact narration revision. |
| 21 | Controlled voice generation and Take approval | PLANNED | MVP | 03 | Explicit spend approval, Slow Natural first Take, original preserved and human approval. |
| 22 | Actual word-level alignment | PLANNED | MVP | 03 | Real word alignment from exact approved Take; never invent timestamps. |
| 23 | Voice-to-visual synchronization QA | PLANNED | MVP | 03,04 | Actual HEAR-to-SEE cue and output synchronization checks. |
| 24 | Director feedback and persistent correction history | IMPLEMENTED_PARTIAL | MVP / V2 | 01,04 | Close Concept Studio and provide scoped revision/feedback history for production; global learning excluded. |
| 25 | Dependency impact analysis | PLANNED | MVP / V2 | 03,04,05 | Mandatory affected dependencies and protected assets; advanced dependency visualization later. |
| 26 | Learning extraction and independent rule QA | PLANNED | V2 | Later V2 | Defer automated lesson extraction and independent rule QA; preserve all existing P0 lessons. |
| 27 | Versioned knowledge promotion and regression prevention | PLANNED | V2 | Later V2 | Defer new global knowledge promotion capability; no automatic promotion. |
| 28 | Unified production dashboard | PLANNED | MVP / V2 | 05 | Existing stage and artifact status, blockers and actual cost evidence; advanced agent analytics later. |
| 29 | Visual, script and voice review console | PLANNED | MVP | 04,05 | Integrate existing script/voice/visual preview and targeted correction interfaces. |
| 30 | Version comparison, approvals and production controls | PLANNED | MVP | 04,05 | Exact versions, approvals, rollback, protected assets and separate spend controls. |
| 31 | Full episode assembly and master QA | PLANNED | MVP | 05 | Ordered approved source bytes, exact frames/duration, all seams, WIP vs locked master and authenticated playback. |
| 32 | Native Shorts and publishing package | PLANNED | MVP | 05 | Three distinct native 9:16 Shorts, truthful packaging and release QA; automated publishing later. |
| 33 | End-to-end production pilot | PLANNED | MVP | 06 | One real new concept-to-release episode with separately approved real work. |
| 34 | Reliability, recovery and final acceptance | PLANNED | MVP / V2 | 04–06 | Mandatory recovery, permissions, replay, rollback, capacity and cost checks now; broader autonomy and subsequent-episode evidence later. |

Official baseline: 5 PILOT_VERIFIED + 2 VERIFIED = 7/34 (20.6%); 4 IMPLEMENTED_PARTIAL = 4/34 (11.8%); 23 PLANNED = 23/34 (67.6%); started or verified 11/34 (32.4%). No task is removed or downgraded and no new credit is awarded for approval of planning.

## 4. Six delivery phases and Definition of Done

### DELIVERY 01 — Concept Studio Completion
Dependencies: approved Director Acceptance Policy v1.1, exact JAVA-05H baseline, existing dependency-equipped JAVA-05G isolated Codex runner.
Use existing JAVA-05H verification handoff. Verify exact source and protected tree identities; compile; execute all approved policy criteria including standard and individual editorial overrides, mandatory denials, exact context/source lineage, V134 migration, concurrent acceptance/rejection and replay, separate episode approval with at most one synthetic RESEARCH_READY workspace, no agent/learning/paid work. Run actual focused Java/Spring/Jackson, disposable PostgreSQL, frontend build/Vitest, Chromium component and authenticated loopback HTTP across three configurations. Record commands, exits, XML and no skipped mandatory tests. Repair confirmed blockers only. Scope: synthetic acceptance, no production activation. Upon PASS freeze Concept Studio feature expansion; retain unfinished live-pilot criteria of item 10. Blocked runner means stop, no Delivery 02 code.

### DELIVERY 02 — Editorial Intelligence Engine (items 11–14)
Dependencies: Delivery 01 integrated PASS; existing Research and Script stages, workspace, production memory and applicable Growth & Retention Policy. Reuse existing service/page/stage contracts/approval mechanism, not a parallel stage engine. Manually supervised structured role handoff: source-grounded research and technical QA, versioned Truth Map with claims mapped to real source URLs/versions/evidence or explicit assumptions and open questions; approved narrative and minute-level Value Map; versioned English narration and SHOT structure. For EP006+ target approximately 12 minutes actual final runtime, justify deviations for Director review, meaningful new insight every minute, three distinct Aha Moments, independent opening 30-second review, three truthful title/thumbnail concepts and viewer promise, three distinct native Shorts candidates. No fake citations, facts or analytics. Acceptance: actual executable synthetic end-to-end from approved concept to Director-approved exact script, source provenance checked, invalid/missing/changed source and stale upstream version rejected, mandatory policy coverage and no implicit execution/spend. Validate in existing runner with actual Java/DB/frontend/HTTP evidence. No protected episode selected or modified; real episode selection requires current state inspection and Director choice. Synthetic editorial readiness is not a real episode completion.

### DELIVERY 03 — Visual & Voice Preparation (15–18, 20–23)
Dependencies: approved exact script/Truth Map and applicable visual/voice policies. Reuse approved asset registry, existing component system, Voice Studio and alignment. Episode Visual Pass and SHOT Visual Pass cover the script; explicit REUSE/EXTEND/NEW, immutable asset/source pins and dependency review, allowed code scope, typed SceneSpec draft. Direction/pronunciation plan, original Slow Natural first Take only with separate spend consent, explicit Take review, actual provider alignment and measured audio duration, genuine HEAR-to-SEE cues. Visual and voice preparation may proceed in parallel, final SceneSpec timing depends on approved actual voice. Acceptance: full SHOT coverage, correct assets, valid paths, exact script/voice pins, reject stale/missing/tampered alignment, no invented timing, no automatic TTS retry or locked asset edits. Test object storage and authorization before paid media. Outcome: production-ready synchronized SceneSpec for the selected episode.

### DELIVERY 04 — Remotion Production & Revision (18–19, 24–25, 29–30)
Dependencies: approved SceneSpec and voice, mandatory storage and cost admission. Reuse existing worker and deterministic Remotion world. First prove one representative native SHOT and Director-targeted feedback loop, then apply to all SHOTs. Build permitted episode-local code, test, source-pin, obtain separate CPU approval, render actual MP4 and inspect decoded output. Revisions preserve originals; affected dependencies/adjacent transitions and assembly explicitly invalidated; unchanged SHOTs reused. Verify text fit/dwell or omission, glossary-only floating cards, no overlap, actual request-on-path motion, camera continuity, audio and real decoded frame joins including moving first 20–30 frames; never frozen predecessor cover beyond frame zero. Preserve approved narration and required breathing. Deliver real WIP cumulative preview after new candidate, independent locked cumulative master after lock (assembly support may be implemented within Delivery 04 before Delivery 05). Mandatory cost/permissions/replay/rollback/capacity tests and actual source/MP4 hashes. No approval inferred from build. Outcome: all required SHOTs actually rendered, reviewed and locked via explicit Director action.

### DELIVERY 05 — Episode Assembly & Release Studio (28–32)
Dependencies: approved exact SHOTs, real source bytes, storage-safe worker; resolve actual assembly and legacy video_data gate conflicts before use. Reuse existing factory coordinator and review interfaces. Assemble ordered approved SHOTs programmatically; exact measured frames/duration/audio, verified SHA and every seam, unchanged media reuse, separate WIP and immutable master; authenticated playback. Produce at least three distinct native 1080x1920 standalone Shorts: paradox, hidden mechanism, engineering trade-off. Verify actual mobile readability, distinct complete payoff and accurate technical story. Review title/thumbnail, description, English captions, chapters, playlist, related video/end screen, distribution plan and analytics capture plan per applicable Growth Policy. No fabricated analytics. Final approval requires actual playable master and Shorts, technical QA and human Director review, not automatic publication. Storage and safety gate is non-negotiable before new media; no DB blob fallback.

### DELIVERY 06 — Real Episode Production Pilot (33–34)
Dependencies: verified prior delivery capabilities and separate real production authorization. Select a suitable new, unlocked episode after checking actual state and Director decision; do not automatically select EP006/EP007 or touch a locked episode. The pilot may supply episode-specific evidence incrementally during deliveries 02–05 once authorized; do not wait to re-do work already evidenced. Full concept-to-release through MediaOS with supervised handoff and existing shared worker, no external editing pipeline. Actual master and three native Shorts, all required approvals and real technical QA. Record actual production cost, time, corrections, reuse, retry behavior, storage and manual actions; recovery/rollback/permission/capacity and no duplication checks. No publish without separate approval. Subsequent-episode reuse and broader reliability remain original item 34 criteria, not automatically closed by the first episode. Outcome: first real Director-approved release-ready new episode through this MVP.

## 5. Mandatory guardrails

Read [Growth & Retention Policy](AT_DIRECTOR_GROWTH_AND_RETENTION_POLICY_V1_20261204.md), [Lean Infrastructure Policy](MEDIAOS_PERMANENT_LEAN_INFRA_AND_STORAGE_POLICY_20261117.md), [Director Acceptance Policy v1.1](MEDIAOS_DIRECTOR_ACCEPTANCE_POLICY_V1_1_20261206.md), AGENTS.md and applicable episode sources before work. Preserve all stage/approval gates, authorization, security, source provenance, protected assets and prior locks. Exactly three normal production services; existing approved object storage, no new media in PostgreSQL, no new services/buckets/volumes. Mandatory actual storage permissions, SHA validation, playback, retention/TTL, resource caps and cleanup verification; warn at 50%, block new media at 65%, protect at 75%; one expensive render at a time by default. Separate explicit paid operation, CPU, production release and publishing consent. No voice regeneration or locked asset change as a workaround. Existing historical media remains protected.

## 6. Deferred backlog

Live Work bridge, autonomous multi-agent execution, advanced learning extraction and knowledge promotion, speculative component generation, advanced dependency graph visualization, agent analytics, revenue intelligence, automated publishing and autonomous scaling. Required P0 checks, basic dependency impact, targeted revisions, rollback, security and cost safeguards are NOT deferred.

## 7. Progress discipline and immediate next action

Maintain original 34-item register and [separate 12-gate MVP readiness register](MEDIAOS_MVP_READINESS_REGISTER_V1_20261207.md). Record exact tested commit, episode context, actual commands/exits/evidence, owner and blockers. Do not award episode-specific credit for historical or synthetic fixtures; record synthetic capability acceptance separately. Update PROJECT_STATE at verified implementation milestones.

Current stop: DELIVERY 01 BLOCKED / RUNNER_UNAVAILABLE, JAVA-05I NOT RUN. See MVP register for actual preflight. Existing prior isolated Codex runner is not mounted or accessible from interactive conversation. Resume in that actual existing runner with this documentation checkpoint and original JAVA-05H code tree. Execute JAVA-05I, repair confirmed blockers only, then freeze and proceed directly to consolidated DELIVERY 02 if mandatory gates pass. No speculative code while blocked.
