# EXEC006 production fast track — Phase 2 reconciliation checkpoint (2026-12-21)
**NO-GO. This is a review checkpoint, not a release branch.** No production deployment, paid AI, voice generation, paid rendering, new infrastructure, production database or storage mutation occurred. No credentials or production row content were retrieved or copied.

## Exact source and runtime pins (Railway read-only observation)
| Target | Git SHA | Deployment | Status |
| --- | --- | --- | --- |
| Active Backend | dc834f342f5005b72c45674a69c6dcda039727ed | b5dad2d8-f91e-475e-87f9-116545ce8a71 | SUCCESS |
| Active Worker | a34de7f233a47541d158abdb0183859a35fab2b4 | 3cf44b56-5b68-4e2e-a8b5-b4e439de38fa | SUCCESS |
| Retained prior common Backend | aa5b0f6ccb8d825c8207b49a3f3dd5cc23efcc59 | f1c4fc86-946e-4e26-ae95-28a552969982 | canRollback |
| Retained prior common Worker | aa5b0f6ccb8d825c8207b49a3f3dd5cc23efcc59 | 167e806c-0248-4a6c-b3ad-0486f8743ea4 | canRollback |

The active backend source is the parent of this checkpoint, tree c0f63328a588bf024c4467fbb92b8d9cfb576f68. Worker logs reported source a34de7f... and 38 factory scenes. Railway services show 1/1 instances and no staged changes. The production source branch is feature/ep0072-shot04-v2-premium-20261218; the original recovery branch remains feature/mediaos-exec006-recovery at b395bc18c1f5b515623696132d66b145a1e1c69c. Its main-based baseline is not the active source; Git ancestry is highly divergent (162 ahead, 2439 behind at time of compare). Never merge the recovery branch wholesale or deploy it directly. The prior retained pair is 19 commits behind backend; its migration catalog differs only by absent V155.

Production startup logs show PostgreSQL 18.7 and Flyway applied V155 after validating 154 migrations. Flyway warned about PostgreSQL beyond its supported version. The local exact catalog has 154 scripts (V140 absent); direct production schema history checksums were not accessible. Existing production object bucket, S3 configuration names, Google config names and DeepSeek key variable name were observed, not secret values or object readback. PostgreSQL volume approx. 930 MB/5000 MB; no backup schedule or PITR shown in the retrieved config. A verified recoverable backup is still required; absence of a schedule does not prove no manual backup exists.

## Migration collisions corrected in proposed (inactive) layout
| Recovery version | Actual production version at that number | Decision |
| --- | --- | --- |
| V121 object metadata | ep002_director_visual_feedback_ledger | retain production V128 external video storage, no new bytea |
| V122 revision video lock | ep002_visual_shot_acceptance | proposed V161 |
| V123 gateway budget | ep002_codex_zero_manual_automation | exact same content already at V141 |
| V124 daily engineering | ep002_director_verified_voice_cue_maps | exact same content already at V145 |
| V125 drafts | isolated_mediaos_verification_worker | exact same content already at V148 |
| V126 DeepSeek source | ep002_recovery_v5_director_approved_script_import | proposed V160, matches previously archived V160 |

No applied migration is edited, renamed, repaired, deleted or reapplied. The two corrected SQL scripts are deliberately outside the runtime Flyway location. They were tested together against the exact V155 catalog on fresh PostgreSQL 17.12, Flyway 11.7.2. V154 and V155 source catalog validation passed after applying the two proposals (default ignore future); this is NOT proof an old binary can safely start or that its application semantics remain compatible. The 154 original checksums and row snapshots across 38 protected **seed** tables matched; the new DEEPSEEK source is accepted and invalid source rejected. V156–159 were found in a separate offline production-lineage handoff (engineering handoffs, durable plans, parent plans, allocation authority): reconcile these before deciding the active release migration sequence. Do not silently skip them or enable out-of-order migrations. If they are deferred, document and renumber any later integration before release. V160/V161 proposals do not constitute permission to deploy.

## Reconciliation progress
The WIP patch is stored as documentation, NOT active source. It applies cleanly to the exact parent tree and contains 52 files from the partial three-way port, including the production UniversalAiGateway.Request tool-list signature adjustment. Java 21 offline compilation passed (463 main sources); no full integration or test compile is claimed. The patch excludes the six colliding migrations, and keeps eight newer existing production classes and five textual-conflict files unchanged, listed in conflicts.tsv. It is not safe to activate yet: no runtime pickup of the proposed DB migrations, no worker contract reconciliation, no full security or financial regression verification. To resume, check out the parent SHA, apply the WIP patch, then resolve only remaining release blockers. Original recovery code, tests and EP909 proof remain on the recovery branch; no need to redo discovery.

## Required gates before production
1. Port the five worker/controller/filter conflicts preserving exact production route allowlists, Google OIDC owner and CSRF, workload credential fencing, all historical source pins and previous publishing behavior. Do not broaden routes or permit new video bytea. Integrate with production MediaObjectStore, not the older replacement. Validate authenticated preview/range, download and hash; actual EP0072/EP008 historical lock and S3 artifact readback still unverified.
2. Keep the existing Universal AI Gateway, tool replay, accounting and trial reconciliation. Production paidAiEnabled() blocks ordinary routes during engineering trial; do not globally flip it. Introduce a narrowly scoped paid SHOT policy/reservation with one-use consent bound to exact Visual Plan/revision/max, fail-closed provider config, no reset of UNCERTAIN, no automatic retry. Validate concurrent engineering + SHOT route with synthetic transport only.
3. Reconcile V156–159 and activate migration proposals only in a final integrated candidate. Compare exact live Flyway history read-only if available, verify a usable existing DB backup/restore point and private object integrity. Rehearse previous paired binaries against compatible isolated synthetic schema (do not deploy or roll back production); future migration validation alone is insufficient.
4. Run targeted compile/tests and authenticated local EP909 workflow from SHOT revision to Video LOCK and final assembly. EXEC006 original and single authorized retry both failed Chromium (terminal); do not resubmit either. Use only a fresh local synthetic smoke/diagnostic to establish browser setup before seeking specific authorization for any new paid render. Actual mobile Director workflow and production smoke are next release phase, not done.

No 90% acceptance claim: significant gates remain, especially integration and real-world readback. Preserve source, locks, approved WAVs and historical media. No push to main, production-source branch or deployment in Phase 2.
