# EX01 — Package V8 continuation checkpoint

Status: IMPLEMENTATION CANDIDATE — NOT RELEASE READY; NO DEPLOYMENT APPROVAL REQUESTED.

Starting candidate: 1c07217f4e6e1d5b6a8efa6cb48591afa6a69e40
Protected production: 3f7c8757f9f85a8632ebe3515f44c57a65fbd3bf
Protected successful SHOT04 render: 18fb8b32-b538-40c9-bc83-fb8c79680129
Historical reviewed source: 8ac399b51b60fd32f73b513b9205e73654cd2c9a
Historical runtime: 815871a5699aef0b10c95bb3d1602860037807ed
Historical source root: acc104edbf27916034dfa601fe32243f95254bcb
Implementation before final fail-closed routing and checkpoint: 5d90d0efd8b1a9777eccfc383f1bba71ad0a091a

Implemented in this candidate:
- Additive V179 immutable package-origin and separate voice/timing persistence; exact historical source plan, reviewed render, predecessor chain and original one-shot film pointer requirements. No automatic history migration.
- Package version store, Director Chat initialization and edit/review reuse; exact bounded package grant, no legacy source coding fallback.
- Exact graph render readiness, CPU queue, immutable receipt, Worker claim/capability and private trusted-bundle rendering; retain approved voice/predecessor preflight and final mux/QA.
- Director UI graph selection and append-only visual revision LOCK for exact reviewed MP4. This does not implement a new canonical SHOT04 film lock or alter the three canonical locks.
- Worker capability remains false until the new package-native and trusted-bundle native smoke gates pass in the build. Do not manually set this capability.

Verification evidence:
- Existing historical verifier b1def211-d25d-4214-9d27-16f75054625c confirmed the prior two rejected requests had zero new AI calls/reservations and identified the original reviewed render. This is not a successful V179 live admission test.
- At 5d90d0efd8b1a9777eccfc383f1bba71ad0a091a, exact JS graph and package receipt regression test bodies executed via isolated ECMAScript in-memory module adapter: 5 scenarios, 43 assertions passed (29 geometry/selection and 14 receipt validation). SHA-256 reference vector passed. Not a native Node test runner or full project build.
- V179 static delimiter check: 8 functions, 16 dollar-quote delimiters. This is not SQL execution.
- Dockerfile includes package graph/receipt tests, candidate pixel comparison and trusted production-bundle synthetic hold/edit native smoke. Native tests not executed. Synthetic predecessor bytes do not prove historical-byte admission or exact historical MP4 pixel parity.
- Java 21 and Node 22 available locally; no authenticated project checkout, Maven, PostgreSQL, Docker or Remotion dependencies in local execution environment. No Railway build or deployment initiated. Full compilation, SQL migrations/integration, TS build, Node runner, native parity and actual authenticated Director acceptance remain unverified.

Next:
1. Review consolidated diff, compile and run existing mandatory Java/PostgreSQL and TypeScript/Node/native gates against this exact candidate in an authorized existing execution path. Fix only demonstrated defects. Confirm V179 schema and historical origin predicate against actual owner data without mutating production history; no rejected credential probes.
2. Verify package admission, new capability and exact graph/voice/timing, independent review, financial ledger, repeat render denial, and immutable visual LOCK via positive and negative integration tests. Confirm old native and protected scenes unaffected.
3. Only request scoped production deployment approval after technical readiness. After deployment, verify matching Backend/Worker SHAs and capability. Perform one authenticated Director acceptance edit within remaining USD 1.00 / max three calls and one render, only after confirming remaining authorization. No retries; no automatic LOCK. Do not declare EX01 complete without a valid real MP4 and Director review.

No additional infrastructure, deployment, paid AI calls or production render was initiated in this checkpoint. Existing production and historical artifacts remain protected. No completion claim.
