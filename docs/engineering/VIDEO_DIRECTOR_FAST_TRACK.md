# Video Director fast track — 2026-12-20

Product-first candidate for new EP009+ DRAFT episodes. Existing engineering parent-plan work remains intact. This is a separate production planning workspace, not a bypass of authorization or a completed native episode pipeline.

## Delivered

- One episode-scoped Director instruction and one local delegation preview. Confirming the plan creates six durable, ordered specialist tasks: research, architect, scriptwriter, storyboard, visual designer, object engineer. No provider dispatch is made by local task creation.
- Optional existing model-proposed delegation, with explicit per-call cost consent.
- Reload by persisted Director task ID; load exact saved delegation membership rather than infer it from recent tasks. Consolidate specialist messages and draft artifacts in the same workspace. Prepare the next eligible cost preview after successful completion, never automatically approve spending. Uncertain or unresolved stages stop continuation.
- Preserve the exact original instruction and prerequisite response in the start prompt; reject oversized complete context rather than silently truncate it. Existing production role rules, reviewed knowledge, actor/episode scope, paid-call consent and native locks remain in force.
- Native research/script/scene review and manual agent workspace remain reachable. No new migration, financial mechanism, provider adapter or changes to protected episodes.

## Observed verification

- Frontend: 204 tests passed across 43 files; TypeScript/Vite production build succeeded (large-chunk advisory).
- Maven attempted: dependencies resolved after trusted CA configuration, backend compile failed (`release version 21 not supported`); installed Java 21 is runtime-only and a full JDK could not be established. No new Java tests executed. Targeted HTTP test source covers local six-stage delegation, persisted membership, blocked dependency and no AI calls, but remains unexecuted.
- No real DeepSeek calls, database acceptance, browser E2E, GitHub Actions dispatch, production deployment, voice generation or render performed.

## Next acceptance

1. Compile with JDK 21, run `ControlDelegationTest`, `ControlAgentProfilesTest` and `ControlCenterHttpTest` against disposable PostgreSQL; verify six-stage progression and exact context handoffs with synthetic responses.
2. Verify actual production provider route, authorized episode pin, independent production financial policy and budget/reservation behavior; do not reuse engineering authorization for production.
3. Exercise the Director page end to end using a new synthetic DRAFT episode. Integrate candidate outputs with native episode drafts and preserve each Director LOCK. Then verify native video production, visual QA, voice, render and master review as separate approved operations.

## VIDEO MVP — Director-approved scope, 2026-12-20

Supersedes automatic full-video delegation as the default. The Director explicitly wants detailed script and visual plan review first, then sequential SHOT revisions/previews/LOCKs, not automatic generation of a full episode. Keep TASK-005 parent execution frozen. The new VideoProductionWorkspace embeds the existing native preparation (Research, Script, Scene) review and lock flows, current SHOT revision chat and voice review. Specialist chat remains an optional auxiliary view within the same workspace; no requirement to visit each specialist. A prospective next SHOT is selected only after all three preparation stages are locked and all earlier SHOT voice/video locks are observed. The server independently guards DeepSeek shot revision against missing scene LOCK or earlier SHOT voice/video LOCKs. It passes original locked narration, voice direction and visual plan through the existing first-pass Production Memory and scoped revision context.

The native ShotRevisionAiClient now supports opt-in `mediaos.ai.shot-revision-gateway.enabled=true` using the existing DeepSeek gateway, strict JSON schema, one-shot operation lease and explicit model/cap-bound preview. No implicit OpenAI fallback when enabled. V160 expands message provenance to distinguish DEEPSEEK from OPENAI, retaining historical values. No existing migration/config edited. Existing native research and creative routes can use their established gateway flags; the production configuration is deliberately separate from engineering trial/ongoing configuration and requires an approved production cap and existing GLOBAL/PROVIDER/TASK ledger limits. No live configuration or spending was changed. Do not remove the engineering/production budget isolation.

Latest verification: complete Java 21 main/test compilation; 26 focused Java tests passed (0 failures/errors/skips), including ControlCenterHttpTest with synthetic transport on a fresh isolated PostgreSQL 17.12 and Flyway through V160 (159 migrations). Unit tests cover DeepSeek gateway dispatch, lease replay rejection, source scope, preparation gates, and previous-SHOT ordering; existing locked-script voice tests passed. Earlier self-attach and Unix-socket failures resolved using the supported Mockito Java agent and PostgreSQL TCP-only loopback configuration in the disposable test environment. Frontend 207 tests passed across 44 files; TypeScript/Vite build succeeded (large chunk advisory). No live provider request, GitHub Actions, production migration, voice generation, render, or deployment. Local PostgreSQL stopped and its task cluster removed.

Remaining product blockers: live configuration of the production DeepSeek gateway and budget/episode scope; browser workflow and end-to-end native Research/Script/Scene generation acceptance; actual generic new-episode Remotion composition/source implementation, authorized render, review and independent video LOCK for the selected SHOT. Generic video panel explicitly displays this gap and cannot falsely mark a video LOCK. No current new-episode video render/LOCK pipeline is claimed. Next engineering task: connect the existing authorized Remotion/worker source, candidate, render and review mechanisms to one new-episode SHOT, then run its synthetic local acceptance before any live render. No automatic production or cross-shot dispatch.

Additional native preparation/overview regression: 31 tests passed, zero failures/errors/skips (Research, Script/Scene, workspace controllers/services and episode overview). Total latest independent focused selections: 57 passing Java tests.
