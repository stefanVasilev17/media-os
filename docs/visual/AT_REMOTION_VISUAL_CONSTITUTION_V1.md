# Architectural Thinking — Codex Remotion Visual Constitution v1

**Status:** Proposed repository-backed visual production contract; activates only after Director review of the PR that adds it.
**Origin:** Faithful operational summary of the attached **Architectural Thinking — Remotion Agent Visual System v1.0** (LOCKED BASELINE, 2026-10-05) and the current Core Production Bible v2.3. The uploaded baseline contains additional precise geometry/state details; the repo's reviewed Remotion components remain the actual implementation authority. **This summary does not claim to reproduce every line of the original source.**
**Scope:** All future Architectural Thinking Remotion SHOT code, scene proposals, shared asset reuse, review, revisions and Shorts adaptation.
**Principle:** ONE WORLD. ONE LIVING MAP. MANY ENGINEERING STORIES. Repeat the world, not the lesson.

## TOP PRIORITY — Director LOCK: audience-only pixels and label clearance (AT-VIS-0021, 2026-11-26)

**AT-VIS-0021 — TOP PRIORITY, permanent Director requirement (2026-11-26): audience-only pixels and label clearance.** Never burn internal production or review metadata into audience-facing Remotion frames, review MP4s, Full Videos or Shorts: episode/SHOT identifiers, `Director Review Candidate`, `Continuity Mock`, `NOT DIRECTOR LOCKED`, revision names, build markers, QA/debug labels and internal status watermarks are forbidden anywhere in the picture. Keep those in MediaOS UI, manifests, logs and filenames only, not inside the video canvas, including previews used for final production and inherited predecessor tails. Keep actual educational labels, approved titles and brand wordmarks. Before visual acceptance, inspect actual rendered frames at the start, every view change, end and seams for internal metadata and label occlusion; no object may cover another object's name, including during camera movement and scale reveals. Validate label bounds against neighboring object bodies at every relevant pose. If clearance is insufficient, move the label into a dedicated readable gap or reposition the node; do not solve only with z-index on top of another object. Preserve locked originals, audio, timeline, cue timing, and production security. Apply this from planning through final Full Video QA. Director-requested EP004 example: remove the SHOT02 footer and its SHOT03 inherited tail; resolve the Primary gateway label trapped behind Alternative gateway in SHOT13 and the same inherited layout in SHOT14/15. The safe label slot is baseline y=447, font size 27, above primary roof y=455 and below alternative body y=418; source SHOT13 moves the label over 12 frames into this slot as the alternative fleet emerges. This is a new revision, not retrospective mutation of locked MP4s.

## TOP PRIORITY — Director LOCK: causally animated living architecture (AT-VIS-0019, 2026-11-26)

**Mandatory global visual quality floor for architecture storytelling.** EP004 SHOT14 V1 is a Director-LOCKED reference for visibly living, dynamic architecture. The Director explicitly praised the real rendered video: “Перфектно!!! Много добре! Ей това е раздвижена архитектура! Много ми харесва! Запиши си правилата в това видео!!! Локваме”. Make motion communicate engineering causality, not decoration. Keep a persistent recognizable map with stable component identities and connected ports. Reveal a new dependency geometrically on its actual spoken cue, animate traffic along the causal path, show a changing workload through packet frequency, and show successful responses only after modeled successful completion; blocked traffic waits rather than masquerading as success. Use distinct but coherent phases: inherited live state, earned overview, sequential causal landmarks, real failure propagation and recovery, simultaneous local-versus-system outcomes where the lesson requires them, then a motivated handoff. Keep subtle server activity and traffic alive during readable holds, reduce intensity for reflection, avoid arbitrary object shaking, repeated zoom loops, decorative particles, frozen maps and full-diagram dissolves. Keep labels short and physically anchored; preserve adequate spacing and legibility at the final camera pose. Reuse the SHOT14 motion recipe, not its topology, coordinates, fixed number of events or cue timing. A genuinely quiet narrative moment may remain quiet. AT-VIS-0019 strengthens, never replaces, AT-VIS-0014/0015/0017/0018, exact decoded predecessor continuity, approved Take/cues, factual accuracy, security and Director approval. Do not present schematic counts or topology as verified production measurements. Validate bounded camera progress, correct temporal event order, causal traffic and response gating, local/global contrast where applicable, final geometry and actual motion before rendering; actual MP4 acceptance remains Director-owned.

**Immutable approved reference:** EP004 SHOT14 — The Architecture Paradox, production commit `e1158d874c63205bffb55e4ea6e0e011e667ea75`, render `404832c1-0b7d-4de7-a95b-1971445d9a4d`, 2018 frames / 67.2667 s / 1920×1080 at 30 FPS, 3,842,133 bytes. Authenticated POST `/film/locks/SHOT14` returned HTTP 200; worker reported real selected Take mux PASS, exact locked SHOT13 SHA/decoded-frame preflight PASS, seam PSNR 44.41 dB and 30 distinct opening frames. Original 9 beats and 20 real event anchors verified; `ready=true`, `blockers=[]`. Backend and Worker SUCCESS at the exact source SHA. Canonical code: `remotion-engine/src/episodes/ep004/Shot14ProductionScene.tsx` (ParadoxWorld), `remotion-engine/src/components/architectural-thinking/EP004Shot14ProductionWorld.mjs` (shot14State, flow, phase, routeFor), `remotion-engine/ep004-shot14-production.test.mjs`. See `docs/visual/EP004_SHOT14_ARCHITECTURE_PARADOX_20261126.md` for the reusable recipe and real cue clock.

## TOP PRIORITY — Director LOCK: persistent-world cinematic diagram transitions (AT-VIS-0018, 2026-11-26)

**Mandatory global motion grammar.** Reuse the Director-approved EP004 SHOT12 V2 repair transition as the default for a change of diagram that shares the same architecture. Keep one persistent living world and stable identities, ports, routes, traffic phase and anchor geometry. At the real spoken transition cue, use one finite, absolute camera reframe plus local geometric reveal/transform and route emphasis; the incoming focus must become readable promptly. The approved reference reaches full reframe in 12 frames (0.4 s at 30 fps) from IDENTIFY, rather than waiting 202 frames for FIX. Treat 12 frames as the default for comparable local refocus, not a mandatory duration for every change of scale or genuinely different diagram. Preserve readable holds and the actual later semantic event: fixing code starts at FIX, never at the camera cue. Avoid full-diagram crossfades, stacked translucent copies, slideshow-like dissolves, frozen holds, nested zoom loops and slow focus reveals. Use a motivated spatial change or clean cue-bound cut for a genuinely distinct viewpoint; no unnecessary transition for its own sake. Subtle local status/glow opacity is allowed; do not mistake this for permission to dissolve two whole diagrams. This complements AT-VIS-0014/0015: distinct narrative views, same coherent world. Always preserve the exact decoded Director-LOCKED predecessor frame at frame zero, real moving continuation, verified selected Take, event causality and approved source. Do not retroactively change locked scenes. Remove redundant explanatory captions rather than replacing them with other metadata (AT-VIS-0017); retain essential semantic labels and factual clarity. Before CPU, compare the pinned reference implementation, test bounded deterministic camera timing, one persistent opening scene, no overlapping full-view opacity, correct event separation, route/label bounds and actual motion; Director reviews the actual MP4.

**Approved reference:** EP004 SHOT12 V2, source `00d06593da7c6d8893618f2d90daaba0a3de725f`, render `9728581f-632b-421f-b004-f96281b00569`, 2613 frames / 87.1 s / 1080p30; Worker completed 5,354,850 bytes, approved Take mux PASS, seam PSNR 44.69 dB and 30 distinct opening frames. Authenticated Director film-lock POST for SHOT12 HTTP 200; Director explicitly praised this transition and requested global reuse. Canonical source: `remotion-engine/src/episodes/ep004/Shot12ProductionScene.tsx` (RepairView, persistent world), `remotion-engine/src/components/architectural-thinking/EP004Shot12ProductionWorld.mjs` (openingMix), `remotion-engine/ep004-shot12-production.test.mjs` (V2 regression). Reuse the pattern, not hard-coded EP004 coordinates, cue names or assets.

## TOP PRIORITY — Director LOCK: multi-diagram visual storytelling (2026-11-25)

**Mandatory global creative direction — AT-VIS-0014.** The Director explicitly praised EP004 SHOT07 V1 for its several distinct diagrams and wants this approach in all future videos. Plan each episode as a coherent sequence of visually distinct architecture views, not one diagram reused for every explanation. Default to multiple purpose-built diagrams within a SHOT when its narration changes engineering mechanism, scale, perspective or consequence: for example a living service topology, a fleet-wide consequence view, an internal component cutaway, a focused causal reconstruction, or a vertical-safe Reel. Each view must teach a different part of the same story, preserve the identities and causal relationships of the system, and use the same premium materials, typography and visual language. Use genuine approved narration cues, motivated transitions and readable holds. Do not insert arbitrary diagram changes, decorative zooms, unrelated architecture or fixed diagram-count quotas. Reuse the design system and assets, not the same repetitive composition. Maintain at least the Director-approved EP004 Full Video quality floor (AT-VIS-0013), exact locked-predecessor continuity and actual Director visual acceptance. This rule applies from script/visual-pass planning through implementation and rendered review; it takes priority over older single-map-only interpretations. Security, factual accuracy, source/voice locks and paid-render consent remain mandatory.

## TOP PRIORITY — Director visual priority — stable orientation and subtle living dynamics (AT-VIS-0015, 2026-11-25)

Preserve the established horizontal router/client/server diagram identity for the same mechanism across SHOTs. Different diagrams are encouraged when the engineering lesson changes (AT-VIS-0014), not arbitrary reorientation of an already approved topology. A vertical-safe Reel is an intentional alternate view: if the predecessor actually ends there, begin with its exact decoded frame and living phase, then transition to the canonical horizontal view without editing the locked predecessor. Use restrained deterministic motion (request/response traffic, local status LEDs, meaningful load or activity changes) and incremental materials/edge lighting refinements on existing recognizable objects. Never replace approved component identities just to modernize, invent cross-region packet routes or telemetry, or add redundant titles. Compare real predecessor and successor, validate port geometry and temporal continuity before CPU; actual MP4 visual review remains Director-only.

## 2026-11-25 — Director LOCK: minimum visual quality floor (EP004 Full Video SHOT01–06)

The Director reviewed the actual published EP004 Full Video and explicitly approved its visual quality as the minimum mandatory floor for all future Architectural Thinking videos. Reference: Full Video 7783e0ec-d8c5-3aa2-9621-694c66ea12e0, six locked source SHOTs, ending SHOT06 V2 render 2b68bda7-8f0d-471f-a2d5-78e5765ac63e. Never regress below this reference: realistic dimensional architecture, premium material/lighting and readable labels, physically coherent moving traffic, motivated finite camera focus, calm holds, causal visual storytelling and seamless locked-predecessor continuity. Modernize when it improves understanding, not with decorative noise. Compare target scene against this reference during code and actual rendered review; Director owns visual acceptance. This approval of a quality floor does not approve unrendered future scenes or waive the exact locked predecessor gate. Ledger AT-VIS-0013.

## Director LOCK — comprehension-first visual pacing (2026-11-07)

**Accepted by the Director for EP002 SHOT02 V2 and every future Architectural Thinking SHOT.** These are permanent five-part art direction rules. They supersede older suggestions to use tiny secondary explanation labels or top-right decorative term HUDs. Do not modify the Script v4.0 archive, approved Visual Pass or previously accepted SHOTs by back-propagation.

1. **Show a cause as a cause.** If the narration says that many viewers click Login at 09:00, visibly depress the actual Login button multiple times using a deliberate repeated-tap animation, then let the scene settle briefly so the viewer can connect input actions with request arrivals. Do not substitute only an abstract counter for the human action.
2. **Give technical words time to land.** Every important spoken term is activated at its genuine, approved voice timestamp, followed by a readable visual hold and calm transition before the next technical idea. Maintain clear hierarchy and avoid rushing camera/labels while the voice explains. A longer silence **inside the spoken recording** requires either a separately Director-approved Take or an explicitly approved no-new-TTS audio editorial pass with exact new cue offsets; never splice voice, fabricate timestamps or desynchronize a locked Take without authorization.
3. **Focus and enlarge the actual architecture.** When the narration names a primary object (API Gateway, Load Balancer, Auth servers or User Database), use smooth motivated camera focus/controlled scale and provide a much clearer larger view of its *own internal components*, not a disconnected generic slide. Keep established node centers, routes, exact service/replica counts, and no overlap. Hold the focus sufficiently for reading and return smoothly to the ongoing world.
4. **Make throughput visible as moving work.** Whenever an arrival-rate or request counter rises, illuminate the real routing paths with moving packets/dots that accelerate smoothly across the existing Gateway → Balancer → Auth → Database topology. The motion and displayed count must rise from the *same verified narration event*, not arbitrary independent timers. Never present demo counts as actual measured customer/server telemetry.
5. **Remove nonessential microcopy.** Drop small captions/mini-headers adjacent to primary object names, top-right decorative term panels, and words like `ILLUSTRATIVE`, `NOW IN FOCUS`, or other labels that do not directly help understand the mechanism. Keep only useful, large readable labels anchored to the architecture or essential event/metric context. A requested simplification is not permission to remove the actual spoken technical term from the scene.

**Review gates:** at every SHOT check (a) cause→effect actions, (b) real voice timing and visual comprehension holds, (c) readable node internals and zero text/camera overlap, (d) paths/counters moving together, (e) strictly useful typography. Source tests and bundle success do not replace Director inspection of the actual 1920×1080 MP4. Do not call a V2 shot Director-LOCKED until the corrected preview is rendered and accepted.

## Director feedback — no one-second architectural objects (2026-11-07)

**Director-observed failure in SHOT02 V2:** several named architecture objects appear and disappear so quickly that the audience cannot read or understand them. A technically synchronized animation is NOT educationally synchronized if the useful information is only visible for about one second. This observation applies to the entire series as an explicit quality rejection rule.

**Production acceptance constraint:** primary named system objects and their meaningful internal labels should have a **target reading time of 3–4 seconds** (90–120 frames at 30fps), including a steady plateau after their controlled entrance. Never rush a camera push-in and reverse immediately; if the real narration spacing is too short, keep the earlier node's internals readable in its existing world position and omit the ineffective whip-zoom. Keep causality, precise term onset, and zero text overlap. Avoid forcing 3-second camera spotlights between back-to-back spoken words: overlapping camera moves can reduce readability even when every animation independently meets its duration.

**Voice-length limitation:** when a key term appears near the end of the approved Take with less than 90 available frames, no amount of scene-local animation can create three full seconds before the audio-backed clip ends. Flag an explicit **VOICE_PACING_REVIEW_REQUIRED** and propose a separately approved edit of existing source audio with genuinely silent pauses plus re-alignment, or a newly approved Take if necessary. Do not silently insert silence, shift terms away from ElevenLabs timestamps, change a selected Take, fabricate cue frames or auto-charge TTS. A code-only V3 pass is **not** evidence that the spoken pacing issue has been solved.

## Director voice pacing — natural sentence holds (2026-11-07)

**Director decision:** SHOT02 narration needs **substantially more waiting time**. For future explanation-heavy SHOTs, plan intentional voice silence around the *end of complete thoughts*, particularly after introducing a major system object or explaining the meaning of a counter. Do **not** chop sentences in the middle of a technical explanation merely to force a camera effect. The visual needs 3–4 seconds of calm reading where the subject warrants it; when voice spacing is inadequate, edit narration timing itself, not just easing curves.

**SHOT02 V3.1 editorial implementation:** use the **existing Director-approved ElevenLabs Take** as immutable source and add nine genuine zero-speech editorial pauses at real source-alignment-derived ends of full thoughts (60+48+66+81+30+81+33+90+48 = **537 frames at 30fps = 17.9 seconds**). Target ~58.07 seconds rather than ~40.17, subject to measured source duration. Original words and voice identity are unchanged; no ElevenLabs generation, no synthetic words and no guessing term times. Original 5 beat and 7 technical term cues are shifted by the same exact accumulated sample-length pauses in both Remotion video and FFmpeg narration. Parent Take and its voice approval remain intact and untouched. This is a **derived review candidate**, not automatic Director LOCK. Require deterministic source alignment validation and Director review of actual edited audio before final acceptance.

**Future rule:** start technical SHOT production with an audio+pacing budget first; use spoken clarity as a hard gate rather than rushing words to fit an editorial clock. Pause specifications belong to verified, named text/sentence boundaries and should be tested against the actual selected Take. Treat audio re-edit as a new approved derived artifact with a traceable source and remapped cues; never silently modify a selected original Take.

## 1. Fixed series identity

Every episode must feel like another journey **inside the same technical architecture world**, not a different presentation theme. Preserve consistent design tokens, shared component geometry, service names, node identity, proportions, animation semantics, camera perspective, architecture geography and visual hierarchy across adjacent SHOTs and related episodes. EP001 approved components and EP002 SHOT01 are the visual references; do not change approved originals to make new code fit.

The style is a premium **Living Technical Interface / Technical Spatial Interface**: dark, precise, engineered, readable, restrained, spatial, architecture-first, selective 2.5D or 3D depth only when it improves explanation. A large browser mock, decorative sci-fi HUD, disconnected dashboard, stack of PowerPoint cards or unrelated diagrams violates continuity.

Full HD widescreen master: **1920×1080, 16:9, 30fps**. Use the entire landscape frame as one world. Do not place a vertical-looking screen inside a boxed 16:9 backdrop. Readability must survive laptop, TV and mobile viewing.

Canonical background: coherent super-dark navy near **#010711 / #020811** with restrained radial depth, vignette and active-subject glow. No bright square panels or decorative particle overload. Typography: **Inter / SF Pro Display / system sans**, clear compact hierarchy, short technical labels, no decorative sci-fi fonts or lecture-sized paragraphs.

### Color and state semantics

- Phone / human UI: cyan, aqua or electric blue.
- Secondary architectural containers: purple/violet.
- Secondary semantic objects: green.
- Context/inactive: dim dark blue-gray; readable near-white primary text.
- ACTIVE/confirmed: green or established component accent, with appropriate movement.
- WAITING/slow: restrained amber, less motion rather than faster noise.
- FAILED/rejected: red, only where the failure is actually occurring.
- QUIET/DIM/future: subdued blue-gray / low-contrast context.
- **State meaning takes precedence over the base identity color.** Never convey status through color alone: use border, opacity, path, glow, motion, shape or interruption.

Canonical conceptual focus states: **HIDDEN → DIM → QUIET → ACTIVE → FOCUS → RESOLVED / FAILED**. An earlier introduced concept should typically remain spatially QUIET rather than randomly disappearing. Do not show all nodes equally bright; earn a wider map through progressive understanding. ACTIVE semantic pills must reuse the approved travelling-green treatment, not a new ad-hoc green flash.

### Motion and camera grammar

Canonical motion: **ARRIVE → ACTIVATE → ASK / REVEAL → EXPLAIN → COLLAPSE → CONTINUE**. Motion must mean progress, relation, decision, waiting, failure, return or reveal; otherwise remove it. Meaningful change is usually appropriate around every **5–10 seconds**, but this does not require a camera move. No decorative drifting, random particles, aggressive flashing, strobe, glitch or excessive bloom.

- CLOSE: human action, critical mechanism, cause or consequence.
- TIGHT / MEDIUM: primary educational view, one object or local mini-world.
- WIDE: relationship across nodes/tiers.
- FULL ARCHITECTURE WIDE: rare, earned payoff, not an early default.
- Camera forward = journey; horizontal = flow; push-in = decision/detail; pull-back = architecture/scale; downward/alternate departure = branch/failure where appropriate; return to Phone = human consequence.
- Waiting must feel slower; failure leaves the successful corridor, not red warning spam; restore returns through already understood architecture.

### Engineering truth and continuity

Scene geography is persistent: do not relocate the same Gateway/Auth/Database between adjacent SHOTs without a semantic reason. Architecture is about boundaries, state, constraints and consequences, not memorizing technology labels. When EP002 source says exactly three Auth replicas before SHOT08 scale-out, preserve that count; a green liveness/readiness probe must not be misrepresented as successful business functionality. Do not show user-facing error before the approved SHOT06 moment. Follow the current Director-approved episode-specific truth and continuity notes.

Voice synchronization is **not** guesswork: bind visual events to real selected ElevenLabs audio and verified HEAR → SEE anchors. Editorial time windows are planning hints only; the actual approved Take + measured duration govern final frame counts. Never invent timestamps. Work should be grounded in the current voice and beat fingerprint.

At least three long-form sequences should remain suitable for strong vertical Shorts, but the original master must remain a proper 16:9 composition. Vertical adaptation is a separate reviewed layout, not simply an unreviewed crop.

## 2. Deterministic-first and reuse rules

**Before Codex writes any scene code**, attempt deterministic production from existing:
1. SceneSpec and approved HEAR → SEE beats;
2. reviewed asset/component registry and pinned source blobs;
3. design tokens, layout and semantic state machine;
4. camera and motion presets;
5. real voice timing and existing continuity map.

Only dispatch **Codex Cloud for Remotion visual code** if the requested scene or revision needs new or changed code, missing component/behavior/camera/layout grammar, or an implementation Codex can meaningfully complete. Do not spend Codex plan allowance for Java, Spring Boot, React MediaOS UI, Maven, PostgreSQL, unrelated backend QA, generic script drafting or status checking. Ordinary scene changes must reuse reviewed primitives instead of redrawing the world.

If something is missing, report the exact missing primitive/behavior/preset; propose an episode-local change. A newly approved reusable design becomes a **versioned component/recipe** only through a separately reviewed promotion, not by silently editing EP001 protected assets or the shared registry.

## 3. Historical failure-prevention preflight (baseline)

The following are already documented **style rejection modes**, not invented historical correction events. Reject a scene draft when it:
- looks like slides, a generic dashboard, a lecture UI or unrelated disconnected cards;
- exposes the complete system map before the story earns it;
- makes the Phone too bulky or visually dominates system architecture without reason;
- displays tiny unreadable secondary pills, oversize prose labels or duplicate captions;
- puts a narrow/vertical composition inside a widescreen black frame;
- loses node/path/border contrast, brightens every object equally or ignores semantic state;
- uses decorative drift, strobe, excessive particles or failed-state red overload;
- changes a protected EP001/EP002 component or style without approved versioning;
- guesses voice timings or uses editorial seconds as real measured event timestamps;
- invents a new UI primitive when an approved component already exists.

## 4. Source authority and exceptions

For each SHOT, follow: **latest explicit Director-approved/LOCKED instruction → locked Remotion Agent visual baseline → applicable approved lessons from the visual ledger → Director-approved current episode Script + Visual Pass / HEAR→SEE → current SceneSpec → pinned reviewed components/tokens → general production Bible concept rules**. If two instructions conflict, stop and report the conflict; do not silently choose a prettier output. An episode-specific Director exception is not automatically a permanent cross-series rule.

The **visual lessons ledger** is append-only and reviewed. An unapproved Codex guess is not a rule. An accepted recurring rule may be promoted from the ledger to this constitution by a scoped reviewed PR. Preserve both the old decision and its superseding decision for traceability.

**Mandatory every SHOT:** read this constitution, the accepted corrections ledger and the sequential SHOT protocol **before opening or editing Remotion code**. Verify the applicable locked source, exact asset import paths, last approved adjacent scene and continuity manifest, report the preflight result, then implement only the authorized SHOT. A file existing in GitHub does not prove Codex read it; production proof must include an explicit compliance report and source/commit review.

## 5. Gates and acceptance

Successful TypeScript compilation is necessary, **not visual approval**. The complete gate is: preflight → scoped Remotion code → source safety checks → typecheck/bundle → authorized preview render (only with separate CPU approval) → style/continuity/voice QA → Director feedback/acceptance → ledger update. No agent may mark itself Director-approved. Fix only the affected SHOT and dependencies; reuse approved unchanged media. No autonomous merge, Railway deployment, paid TTS, OpenAI API or YouTube publishing.

**Important deployment boundary:** V119/V120 currently implement EP003+ whole-episode Codex handoff and factory contracts. This written decision does **not** mean one-SHOT-at-a-time dispatch/preview gates have been implemented in MediaOS. Production code must be adapted and independently tested before claiming that capability.


## AT-VIS-0022 — Meaningful symbols and no explanatory filler

**AT-VIS-0022 — Director rule: meaningful visual symbols and no explanatory filler (2026-11-30).** For every future SHOT, use recognizable physical or semantic objects whose purpose can be understood without narration. Do not use anonymous arrays of small blocks to represent a large download when a recognizable file/download silhouette communicates the concept. Remove redundant explanatory filler such as “Same data · Uniform delivery” and “Illustrative model · Decimal units” from audience-facing frames when the spoken example, quantitative units and comparison already convey the meaning. Keep essential factual qualifications (hypothetical vs observed, measured scope, assumptions when necessary), source/provenance where needed, meaningful labels, real cue timing, and exact predecessor continuity. Do not retroactively edit Director-LOCKED MP4s. Verify actual rendered clarity at Director review.

## Director LOCK — EP005 premium visual quality floor (2026-11-30)

The Director explicitly approved EP005 SHOT03 V1 with no corrections and instructed that EP005 is the most modern architectural episode and visual quality must only improve from this point forward. Use the actual approved EP005 SHOT01 V3, SHOT02 V2 and SHOT03 V1 as the minimum visual quality references for future comparable architecture scenes: recognizable premium spatial Three.js objects, restrained engineered materials and light, causal camera motion, continuous on-path traffic, clear labels and no redundant copy. Improve clarity, motion and engineering storytelling without increasing visual noise or requiring 3D where a simpler representation teaches better. Preserve AT-VIS-0021/0022, exact source and audio, real provider cues, immutable predecessor, separate Director render consent and actual MP4 visual review. Do not retroactively restyle approved media or claim a source-only scene meets the floor without real visual review. SHOT03 approved source `88ff029cfcf6d63f425e20c46aa5b08c914fa58e`, render `91c7c539-3d98-4462-b1f3-8cbc2930e52e`, 1740 frames, 58 s, actual seam PSNR 46.35 dB, 30 distinct opening frames; Director LOCK recorded in PROJECT_STATE.
