# EX02 — verified production inputs and SHOT05 creative contract
Status: PRODUCTION INPUTS VERIFIED. Not render-ready. No runtime change or deployment.
Baseline: 9c95d35d51f1a1ec65fac9a8506bb9e24fa7c704. Verification date: 2026-12-28.
Railway Backend e93b7168-740e-4c56-b4e1-7506e6b051ec, Worker 71c63bcd-8f5c-4170-ab58-7e5492853c35.
Read-only evidence: 1b76fd3b-6652-4605-ae02-a31ac91f9c09 and 8bde66bf-61cf-4df8-92d9-9cffcf576230, both VERIFIED. Source SHA recomputation matched original package.
Package 9dac04aa-6177-4a24-8f82-3b76d9242c68, EP0072, source SHA-256 acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b.
## Canonical predecessor
- SHOT01 f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4
- SHOT02 2c67e4b3-45e2-4fc5-a479-a233ba4005ec
- SHOT03 78328b4d-6d3f-48e9-8ea9-5dc4beb86500
- SHOT04 0eb7a1b6-994c-47f7-93b3-3ab6d6dcbd10; both locks confirmed in DB. MP4 SHA-256 8cd114864533759255f5f3f0749f51620bcc01e36316eeb968df764e9298c6a7, 3836303 bytes, 1593 frames.
- SHOT04 graph a9db6d81-3f52-4f58-a927-308660bda8a9, run bc7c6a37-782c-4340-aa79-a4292b652025, voice take 45907ec6-f923-422e-b791-202d4fa13db3, voice SHA-256 291f1d94d4ca19286be3b1b4f0eeccda007cbc025560e11af6d840db5ed57ae3.
- Historical SHOT04 18fb8b32-b538-40c9-bc83-fb8c79680129 and original SHOT01 film pointer f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4 preserved.
- SHOT04 edit and independent review: SETTLED 1267 and 1636 USD micros, respectively (AI only, not full production cost). Historical UNCERTAIN hold 307200 micros unchanged.
## Remaining production
12 shots total. SHOT05–SHOT12 have zero voice takes, zero unresolved voice requests, no canonical LOCK. Titles:
05 A number anyone can see
06 One stolen key versus a broken algorithm — a trust failure
07 The price of keeping payments moving
08 A second proof goes to the bank — independent evidence
09 A healthy bank check is not a healthy network
10 A real RSA encryption dependency — strong AES, exposed key
11 Replacing trust across organizations
12 Crypto agility is the real defense — back to coffee
## SHOT05 exact creative inputs
Revision 1, narration SHA-256 3f9a5ce8fd60bdd346b42de930ef2bd2cce6822b8dbc7ca398ae1f2143151a01.
Original and current narration match:
> Take two primes, seventeen and twenty three. Their product is three hundred and ninety one. Reversing this tiny example is easy. But a two thousand and forty eight bit RSA modulus has six hundred and seventeen decimal digits. This much larger number can be public. Finding its prime factors is intended to be extremely difficult. Recovering them would undermine the private key’s protection.

Original voice direction: Existing creator clone in ElevenLabs, subject to verified profile and spend authorization. Calm senior architect, natural documentary authority, story-first delivery, clear technical pronunciation and natural pauses. Initial Slow Natural Take; no artificial speed-up. No narration changes. Actual approved audio and measured word alignment govern visual timing.
Original visual goal: DIRECTOR APPROVED OUTLINE — FINAL SHOT VISUAL NOT LOCKED. Use exact narrated arithmetic and representative RSA modulus scale. Starting frame: transition from public verification key into conceptual math view. Camera: focus on numeric scale and return to key protection; no distracting camera movement. Ending: retain public modulus context for SHOT06. Editorial duration 30 seconds; actual frames NOT yet determined.
### TIER++ proposed scene (requires creative approval)
Use existing UniversalSceneVisual navy radial background (#132842 to #050b18), Manrope/Inter, restrained cyan #00D9FF for public information and amber for secret mathematical factors. 1920x1080, 30 fps. No external assets, no invented real key, no new renderer per shot. Use credential-vault@1 only for protected key context, payment-card@1 only if the predecessor composition requires it. Reuse exact asset IDs and pinned blob identities from UniversalSceneAssetCatalog. Keep math typography dominant, avoid dense architecture diagrams and decorative packets.
- Opening: recover last decoded frame of canonical SHOT04 from private MP4 with exact receipt; preserve the verifier/public key context into the scene via eased seam. Do not replace original video.
- SHOT05-B01 "seventeen and twenty three": stable IDs prime-17, prime-23, label-primes. Two amber number cards, left/right in central math field. No claim these are real RSA key factors.
- SHOT05-B02 "three hundred and ninety one": stable IDs multiply-symbol, toy-product, reverse-arrow. Compose 17 × 23 = 391 in one clear row. Briefly reveal reverse relation 391 → 17 × 23 to explain the easy toy example, without showing a factoring procedure.
- SHOT05-B03 "a two thousand and forty eight bit RSA modulus": transform the toy public product into a cyan public-modulus panel, label RSA-2048, keep smaller toy equation as reference. No claim a particular payment card uses this size.
- SHOT05-B04 "six hundred and seventeen decimal digits": label scale exactly "617 decimal digits"; use an abstract digit strip or grouped marks, not a purported real public/private key. As narration continues, distinguish "PUBLIC MODULUS" from concealed "PRIME FACTORS" without operational factoring steps.
- SHOT05-B05 "Recovering them would undermine the private key’s protection.": stable protected-key asset credential-vault@1 and simple dependency indication. Preserve public modulus context into SHOT06. Do not imply RSA is unconditionally impossible to break.
Actual start/end frame boundaries must be derived from approved audio via EpisodePackageCueTimingVerifier. No synthetic cue values or guessed duration. Not a completed graph or render.
## Demonstrated code blocker and next authorized action
V180.1 package graph initialization uses originalRenderPath in PackageShotSceneController, UniversalSceneVersionStore.canInitializePackage/seedPackage, V179 universal_scene_package_origin_candidate restricted to historical SHOT04. Native factory can seed a blank graph from approved inputs, but its timing has a native voice FK and native episode admission. PackageShotSceneService (V163) has existing package voice/worker/render adapter limited to EP007 SHOT06, not an authorized EP0072 replacement. DirectorQuietEpisodePage has no EP0072 SHOT05+ render panel. Ep004DirectorSimpleFilmController composition and canonical selection support only EP0072 SHOT01–04 and explicitly block automatic assembly. These are confirmed production blockers, not just flags.
Reuse native first-pass scene kernel, package voice selection and cue verifier, typed immutable receipts, reviewed graph pipeline and existing Remotion composition infrastructure; do not broaden historical admission or copy native voice records. Build one consolidated candidate for generic package first-pass scene creation, renderer admission, worker media access, canonical locks and final assembly. Keep existing protected package V8 continuity unchanged. Require exact owner, current approved inputs, full predecessor chain, bounded AI/render approvals and independent review.
Immediate production prerequisite: no approved or saved SHOT05 take. Existing authenticated MediaOS Voice UI offers one Slow Natural generation for exact saved script, followed by Director listen/approve. Existing endpoint accepts one paid consent and request ID, but no confirmed hard USD cap. Do not generate without explicit financial approval, do not retry an uncertain call. No paid operation or deployment performed for this checkpoint. No production code change; mandatory regression gates have not been executed for EX02.

## SHOT05 approved voice — 2026-12-28 (supersedes earlier missing voice state)
Authenticated generation and approval returned HTTP 200 at 21:12:33 and 21:12:36 UTC. Read-only evidence 0db4928c-7631-4a04-b1fe-1972fffb6ff9 and 58c0548f-5d57-4a75-97ad-7a809f64e68f VERIFIED.
- Shot ID cf452f72-2067-4e80-bc77-94b08e9cd4b9; selected take 0a9333a1-f9d1-4a63-995f-2d9f9dbde098; revision 1. Original narration SHA matches above.
- Voice SHA-256 dbe32fab1ca3b346378a750e004fc87ea81b66735c533a4f8231764b2b2f17ca; OBJECT_VERIFIED; audio/mpeg; 461887 bytes; 28.8 measured seconds, 864 audio-only frames at 30 fps. Delivery mode ELEVEN_V4_AUTO_SLOW_NATURAL_PAUSES_V1. Spoken hash matches original. Preserve exact stored audio; no regeneration.
- All five cue anchors verified in actual provider character alignment, with the deployed 0.75 s tolerance and exact Slow Natural pause-tag normalization. First diagnostic script used incorrect delivery-mode name; corrected verifier passed. These are audio-relative cue starts (ceil at 30 fps), not final scene timestamps. Final predecessor seam offset requires a verified generic package contract.

| Cue | Start s | End s | Audio-relative start frame |
|---|---:|---:|---:|
| SHOT05-B01 | 1.441 | 3.041 | 44 |
| SHOT05-B02 | 4.801 | 6.321 | 145 |
| SHOT05-B03 | 10.161 | 12.961 | 305 |
| SHOT05-B04 | 13.361 | 16.001 | 401 |
| SHOT05-B05 | 25.569 | 28.641 | 768 |

Next: implement and verify the demonstrated generic package first-pass production blocker. Existing voice can be reused exactly; no paid AI or CPU render authorized in this step. Production remains V180.1. No claim of render readiness.
