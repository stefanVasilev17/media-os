# AT Premium Component Library V1 — Director-approved production direction

## TOP PRIORITY — Director-approved modern architecture: Three.js + premium glass + reference fidelity (AT-VIS-0025, 2026-12-16)

[AT Modern Architecture Standard V1](../visual/AT_MODERN_ARCHITECTURE_STANDARD_V1.md) is the priority style floor. New source candidates: `ATPremiumGlassV1.ts` and `ATPremiumTypographyGate.tsx` in the protected shared component directory, source `169dee3ddd7a7dce243d3aba7446ed375701b2e3`. Prefer these alongside existing Three.js geometry/camera/port/state primitives for new scenes. Use actual local Manrope Variable, reference palette, layered materials and semantic icons. They remain source candidates pending native verification and actual visual approval, not newly registered catalog IDs or retroactive replacements for locked components.


Date: 2026-12-02
Director decision: EP006 Component Consistency Pass V1 LOCKED; develop reusable, deterministic premium visual mechanisms to increase quality and reduce future production time. The specification is approved; the new source assets are CANDIDATES until native build, actual visual QA and Director acceptance. Do not equate approval of the architecture with visual approval of an unrendered component.

## EP006 locked editorial constraints
- Title: What Happens When AI Starts Spending Your Money?
- Exactly 12 SHOTs; approximately 12 minutes (actual approved voice alignment is authoritative).
- Script & Visual Storytelling Pass V1 Director-approved in conversation; preserve exact original narration and scene story. GTA 6 / EP005 is the premium production baseline; simple English term → explanation → living visual mechanism → human consequence. Minimum three Reels. TIER S+++ is the editorial quality target, not a measured result.
- Final message, verbatim: "Intelligence can make decisions. Architecture must control their consequences."
- One continuous world; no static slides, audience-visible production metadata, decorative status overlays, unearned success, or changes to previously locked SHOT sources/media.

## Source evidence and isolation
The inspected EP005 worker commit is 5cddade33a05186db8723d4944fde6c76a23498e; backend successful source f86000b47a3a2f3cc9c6a13f86cf33f93715a215 (base of this additive change). EP005 PremiumConsole.tsx exported MachinedHousing, ATCameraRigV2, ATTrafficPathV2 and ATConsoleV2. PremiumCache.tsx exported FileToken, Rail, Packet, origin storage and edge cache. EP005 SHOT05–12 included episode-local Gate, ControlService, Proof, IdentitySlot, KeyToken, Route and RegionStorage. The legacy registry remains at 15 (12 locked + 3 review-only), and its historical source files and hashes remain unchanged. No old shot edits, logo assets, hardcoded GTA topology, source-specific cue frames or paid generation.
 
## New candidate foundation
Source module: remotion-engine/src/components/architectural-thinking/ATPremiumVisualsV1.tsx.
Pure deterministic model: ATPremiumBehaviorV1.mjs, typed declaration ATPremiumBehaviorV1.d.mts.
Candidate catalog: backend/src/main/resources/episode-production/remotion-premium-assets-v1.json. Exact source dependency hashes and explicit review status. Import directly from the named premium module (not legacy index). This catalog is repository-discoverable; the original Java preflight initially read v1 only. The later EP006+ integration below adds candidate discovery without changing the main-only production pin. Do not add these IDs to the legacy registry, count them as approved assets or enable auto-dispatch. A separate episode-aware runtime catalog/preflight/source pin extension must be validated before UI automatic resolution.
 
| Component | Purpose |
| --- | --- |
| ATPremiumHousingV1 | EP005 machined bevel/metal geometry without GTA-specific content |
| ATPremiumCameraV1 | Deterministic orthographic camera with explicit pose |
| ATPremiumPortV1 | Typed connection anchor |
| ATPremiumNodeV1 | Composable premium housing, ports and internal geometry |
| ATDataTokenV2 | Request, response, document, authority and credential shapes |
| ATTrafficPathV3 | Full 3D polyline and deterministic frame-bounded packet sampling from the same geometry |
| ATPortRouteV1 | Resolve stable world-port IDs and use exact endpoint coordinates |
| ATVerificationPipelineV1 | Checks derived from rule inputs; only terminal valid outcome may enable allowed output |
| ATRecordStoreV1 | Visual operation lookup, conflict, expiration, reconciliation or reuse |
| ATAuditEventStreamV1 | Deterministic correlated, bounded event history |
| ATStateTrackV1 | Explicit state graph; events ordered by frame and sequence, illegal transitions rejected |

Helpers: evaluateChecks, sampleVerification, sampleStateTimeline, collectWorldPorts, resolvePortRoute, routeSegments, sampleRoute, sampleTransit, operationLookup, projectEvents, checkProjectedBounds, checkLabelClearance and ATProjectBoundsV1. The models are visual simulation, NOT financial/security production implementations, not real cryptography and not a universal payment exactly-once guarantee. For currency examples pass integer minor units with scenario-level input validation. A valid policy is not proof of payment; timeout is not decline; lookup does not mutate or execute payments. Reconciliation must verify original operation and separately enforce one-ticket authority. New keys are not authorized merely because lookup finds no record.

## Required EP006 usage / domain work remaining
| SHOT | Candidate reuse and required story-specific composition |
| --- | --- |
| 01 | Phone shell / AI assistant, purchase intent, premium housing |
| 02 | Agent core, side-effect demonstrations, state track |
| 03 | Signed mandate / proof token, authority store and verification |
| 04 | Orchestrator and tool gateway, port routing, parallel transit |
| 05 | Airline offer / pricing and inventory state track |
| 06 | Verification pipeline: $550 vs $500, independent rejected route |
| 07 | $480 transaction binding, credential vault, distinct credential token |
| 08 | Processor, card network, issuer compositions; authorization vs capture |
| 09 | Lost return message and unknown state; hypothetical duplicate isolated |
| 10 | Same operation key, record lookup, reconciliation and retry |
| 11 | Ticketing and capture separately; audit event stream |
| 12 | Human result and full architecture reveal with projected safe bounds |
The domain-specific ATPremiumPhone/ATAIAgentCore/ATCredentialVault, payment/airline compositions, actual EP006LivingWorld, cue choreography and readable labels are not implemented by this foundation. Compose them from the new layer after native build and visual QA, do not claim they're already present. The exact locked full script/visual package is still a separate intake step.

## Production behavior and promotion contract
1. Search both the immutable legacy registry and this candidate catalog first. Prefer compatible components and parameterization before new geometry. Use per-component version and exact blob hashes; no shared API changes that mutate approved previous outputs. 
2. Stable model inputs determine visual output (rules, data, world ports, state transitions, frame). Never hardcode five green icons and one red icon. Keep separate state and identity color; shapes and labels must convey meaning. Use semantic cue timing from approved audio, not preview guesses.
3. All visible path geometry and actual transit sampling must share the same polyline and transform, including physical port anchors. New paths affect only eligible new requests. Preserve packet identity/progress and actual last-frame lineage at every cut.
4. Use ATProjectBoundsV1 + checkProjectedBounds + checkLabelClearance for actual scene geometry and labels at every relevant camera pose including final reveal; helpers do not constitute an already-wired global gate. Existing 1080p typography and real voiced glossary dwell rules remain in force. No clipping, off-path particles, or labels crossing nodes. Validate actual encoded frames, not only model math.
5. Native node regression suite at remotion-engine/at-premium-behavior-v1.test.mjs is added to existing shared worker Dockerfile build; 24 pure regression cases were exercised in the JavaScript tool runtime during authoring. Native Node suite, full TypeScript and Remotion bundles, actual MP4 QA and deployment not yet observed. Only after native validation, real preview and explicit Director acceptance may component status change to LOCKED. 
6. Preserve lean infrastructure policy: exactly existing shared services, no new services/buckets/volumes, no Postgres media blobs, no provider/TTS/CPU render dispatch without separate approval. This change is source-only on isolated candidate branch.

## 2026-12-02 — episode-aware Java integration candidate and source package

EP006+ preflight now discovers the separate validated candidate catalog and reports explicit review/build/source-pin requirement. Legacy resolve(), catalog(), fingerprint(), and main-based production pin remain unchanged. Candidate alias shadowing and status promotion are rejected; an invalid candidate catalog blocks EP006+ only. Read-only verifyPremiumCandidate(episode) verifies three exact paths and hashes at the immutable catalog commit, not a production pin or dispatch authorization. Existing preflight response exposes catalog discovery; the separate candidate pin method is not yet a new authenticated UI endpoint. Added five JUnit tests; Maven execution and full Remotion build are unverified. EP006 source package: docs/episodes/ep006/EP006_Director_Locked_Episode_Package_v1.json (12 shots, 720 editorial seconds, 82 literal ordered visual cues, including 21 exact spoken glossary anchors, 1790 words counted by whitespace, 3 Shorts candidates). Unimplemented domain compositions are deliberately explicit asset keys, not falsely matched to generic primitives. Actual voice timing, MediaOS intake, Director-confirmed exact file hash, native builds, rendered QA and deployment remain separate gates.

Package SHA-256: `cf58a18e7ea3ae68505052be5a87491a994e5644e22f26460db359c70a3f83a6`. 113 structural/cue checks against the inspected validator constraints passed in the connector JavaScript runtime. This is not a native Java EpisodePackageValidator execution.

Native test attempt: local Node 22 and JDK 21 are available, but GitHub DNS and Maven/dependency resolution are unavailable in the local runner; exact source transfer failed integrity before execution. No new Railway fork or service was created. Native test status remains pending; do not infer a build PASS.

## 2026-12-02 — Native Node verification completed on retry

GitHub connector and Railway API accessible. Local terminal DNS still cannot resolve github.com, api.github.com, registry.npmjs.org or repo.maven.apache.org. Exact GitHub source was transferred successfully on retry and independently verified using `git hash-object` before execution. Behavior source blob `59f1518c7d9d8f3d65ad1859b27d23a8b7ec9f11`; test suite blob `140e3eacec8626d66e3e0da15c426ec6716f1cf0`; both from commit `2faf704be7ea70f33b6daf94e65efa23632c7da5`. Executed `node --test at-premium-behavior-v1.test.mjs` using Node v22.16.0: 24 tests, 24 pass, 0 fail, 0 skipped, exit 0. This supersedes the earlier native Node pending status. Maven executable and necessary Java/Remotion dependencies remain unavailable locally; full Java/TypeScript/Remotion build and visual QA remain pending. No new infrastructure or production deploy.
