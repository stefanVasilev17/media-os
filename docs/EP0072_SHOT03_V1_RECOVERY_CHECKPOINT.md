# EP0072 SHOT03 V1 — recovery checkpoint (2026-12-15)

Status: ISOLATED_CANDIDATE_NOT_READY_FOR_RENDER. No production change or render.

## Exact provenance
- Production baseline: 26a2fa0f9a736e7bd1a2f0e9528b03c6071ef7e7; tree 703cf339f64d2c35228622379d8b47af2ab62d89.
- Earlier prepared SHOT03 implementation tree/blob identifiers were not recovered. Full baseline tree was read (2020 entries, not truncated). GitHub search, prior-context retrieval and artifact listing did not locate the earlier candidate; not proof that no dangling objects exist.
- Isolated branch: feature/ep0072-shot03-v1-recovery-20261215.
- Java timing contract and synthetic smoke: 24f4aa3a0d5a153565cf125993e07dde7ee4fd83.
- Three.js candidate and timing tests: 2bb99bee904d4a13e8d8a8e7edac8e568f30c617.
- Native media helper and FFmpeg synthetic tests: ddecbf7720076f6baa361c7a25dcfc7021353ca5.
- Independent compare: 3 commits ahead, 0 behind, 7 new files only, no modifications/deletions.
- Tested/transpiled local Git blob SHA matches remote tree for all 7 source/test files.

## Protected inputs
- Package: 9dac04aa-6177-4a24-8f82-3b76d9242c68; original SHA acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b.
- Original SHOT03 narration SHA 9a1258647d84c540ced49771ac50de5ade12284db6f3af42d2069bd9e5522b82.
- Original anchors: SHOT03-B01 authenticate a chip locally without first asking the issuing bank; B02 That does not automatically authorize a payment offline.; B03 a chain of signed certificates; B04 This is where RSA can enter.
- Locked SHOT01 V10 f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4; locked SHOT02 V3 2c67e4b3-45e2-4fc5-a479-a233ba4005ec.
- SHOT02 visual source 6d05981aba95d94a7a4d7468763fdc578f796a04; MP4 6781914 bytes SHA facb82054e666f068315b3e694e8a3fa232cbdeea32dfb801cadbe832186e90a; 1594 encoded frames; decoded final PNG index 1593 SHA 9eb3c672299b76b18dbfa946effc4604c60c1c4325d2ffdc370f9e7a42ffd063.
- Railway prior proof logs at 2026-12-15T21:02:53.821Z: originalLocks=2, originalFilmPointer=PASS, original narration and four anchors PASS, voice=APPROVED_TAKE_MISSING. Retrieved all 25 JPEG preview log chunks for visual reference only; not the production PNG.
- Frames 0–17 exact predecessor hold; frames 18–53 eased transition; frame 54 earliest narration. Candidate moves to centered card before first cue, then cutaway on first original semantic anchor; native visual agreement with approved prototypes remains unverified. RSA challenge signing is SHOT04, not SHOT03.

## Actual tests
- JDK 21: compiled exact Java timing class and dependency-free smoke; 13 checks passed. Not full Maven/JUnit/backend regression.
- Node 22: 7 timing-model tests passed, including every frame in a synthetic 655-frame fixture. Not native Remotion pixels or real provider timing.
- TSX syntax/transpile: zero TypeScript syntax diagnostics. Not full dependency-aware typecheck or bundle.
- FFmpeg: 3 test cases passed using isolated synthetic media only: fail-closed wrong predecessor/hash; decoded index 1593 matches fixture RGB frame hash; H264/AAC mux preserves decoded video frame hashes and original WAV bytes, adds 86400 samples of leading delay, checks first 53 frames near-silent after AAC and subsequent signal. Real voice alignment, final frame-53 AAC pre-echo and production encoded seam remain unverified.
- No positive production PNG validation was performed in local runtime; the exact earlier production proof is preserved. No synthetic image used as production predecessor.

## Remaining integration and release gates
1. Complete full native Remotion dependency-aware build, geometry/label/motion/frame QA using actual locked predecessor (never JPEG or fixture for production).
2. Integrate exact owner-scoped SHOT03 backend readiness/queue, Director route allowlist and audited POST, worker claim/fencing, private predecessor and approved voice retrieval, final callbacks, frontend Director panel, registry and worker capability. New candidate is NOT registered or reachable by production. Pure helper checks are not authorization.
3. Obtain exact approved SHOT03 Voice Take via existing Director voice workflow. Do not generate, approve or substitute audio without authorization. Validate actual provider cues, input SHA and sample offset.
4. Full Java and worker/security regression tests; confirm protected old source/locks. Resolve GitHub main and Railway configured source divergence non-destructively via an explicitly verified exact candidate pin only after QA. Main 946acf941c4aef285eebb0dbc21faf8d98ed5c6f remains unchanged; Railway configured source previously reported 921f13a8a4e3ce371a20ddcaaf365d4ffed497f4.
5. Existing Backend dc141168-1da0-47ae-8cfc-725594029f28 and Worker 247dc68e-68e7-44b2-a774-d1c322786747 independently rechecked SUCCESS at 26a2fa0f9a736e7bd1a2f0e9528b03c6071ef7e7 after candidate commits. No new deployment or source/config change made. Do not call ready until matching live source, heartbeat and authenticated readiness are verified.
No force-push, locked asset changes, new infrastructure, voice generation, production rendering, publication, SHOT03 lock or approval bypass.
