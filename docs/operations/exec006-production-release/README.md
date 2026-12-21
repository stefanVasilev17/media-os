# MediaOS EXEC006 fast production release — integration checkpoint

Owner explicitly approved production deployment, downtime and proceeding without a fresh backup or paired rollback rehearsal. No destructive DB actions, new infrastructure, paid AI, voice generation or paid rendering authorized. Existing Google auth, private storage, prior episode locks and financial reservations remain protected.

Candidate 8ff62b8159323a068c970acf686c43e8193bed37, main 946acf941c4aef285eebb0dbc21faf8d98ed5c6f, common ancestor e6ee0fbb30f023fc4c5022fccd03ff42d670b0fb. Three-tree analysis: 22 main-only files integrated byte-for-byte; five overlapping older main files archived byte-for-byte in main-archive (not executable). The active production-line candidate versions of AGENTS, PROJECT_STATE, cumulative EP003 implementation/tests and locked visual sequence remain authoritative; old main history is preserved as the first parent. No source or applied migration changes relative to the verified candidate; the only additional files are documentation and archive entries. The old EP003 manifest and script must not replace the newer production sequence. This merge does not itself constitute deployment success.

Main-only files:
- README.md
- docs/engineering/AT_DIRECTOR_GROWTH_AND_RETENTION_POLICY_V1_20261204.md
- docs/engineering/AT_DIRECTOR_P0_EPISODE_CUMULATIVE_MASTER_ALWAYS_AVAILABLE_20261114.md
- docs/engineering/AT_DIRECTOR_P0_GLOBAL_VISUAL_MOTION_AND_QA_20261113.md
- docs/engineering/AT_DIRECTOR_P0_INVISIBLE_CROSS_SHOT_CONTINUITY_20261113.md
- docs/engineering/AT_DIRECTOR_P0_PAIRED_TECHNICAL_TERMS_AND_NARRATION_BREATHING_20261114.md
- docs/engineering/AT_DIRECTOR_P0_TECHNICAL_TERMS_ONLY_INFO_CARDS_20261114.md
- docs/engineering/AT_DIRECTOR_P0_TEXT_DWELL_OR_OMIT_20261114.md
- docs/engineering/AT_EP003_SLOW_NATURAL_FIRST_TAKE_NO_REGEN_20261113.md
- docs/engineering/AT_P0_CONTINUOUS_MOTION_NO_STATIC_PREDECESSOR_COVER_20261114.md
- docs/engineering/EP002_TIERPP_DIRECTOR_LOCKED_VISUAL_REFERENCES_20261108.md
- docs/engineering/EP004_SHOT01_V4_DIRECTOR_RENDER_READY_PRODUCTION_HANDOFF_20261120.md
- docs/engineering/EP004_SHOT02_CONTINUITY_FOUNDATION_20261120.md
- docs/engineering/EP004_SHOT02_DIRECTOR_VOICE_READY_20261121.md
- docs/engineering/MEDIAOS_ROADMAP_V1_DIRECTOR_LOCK_20261102.md
- docs/episode-memory/EP002_SHOT03_VOICE_PREPARATION_20261108.md
- docs/episode-memory/plans/2026-11-13-ep003-script-v0-4-director-locked.md
- docs/visual/EP002_SHOT02_V7_DIRECTOR_LOCK_20261108.md
- docs/visual/EP002_SHOT06_V2_DIRECTOR_LOCKED_VISUAL_LESSONS_20261109.md
- docs/visual/EP003_CUMULATIVE_LOCKED_MASTER_SHOT01_SHOT02_20261114.md
- docs/visual/EP003_SHOT01_V2_DIRECTOR_LOCKED_20261114.md
- docs/visual/EP004_SHOT01_V8_DIRECTOR_LOCK_20261120.md

Archived overlapping main files:
- AGENTS.md
- PROJECT_STATE.md
- cumulative-engine/ep003-assemble-master.mjs
- cumulative-engine/ep003-assemble-master.test.mjs
- remotion-engine/ep003-director-locked-visual-sequence.json
