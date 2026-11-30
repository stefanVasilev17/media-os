# EP005 dependency baseline candidate — 2026-11-30

Status: PROPOSED / NOT DEPLOYED / regression tests not executed. Director approved the Component Consistency Pass and requested the next step. This isolated branch is based on the verified EP004 production source, not main.

- Repository: stefanVasilev17/media-os
- Branch: draft/ep005-premium-foundation-20261130
- Immutable EP005 input baseline: 87ca5073700dbdbb71e8710d8eb5b68cff0a5989
- Baseline provenance branch: draft/ep004-shot06-server-fleet-previz-20261124
- Worker deployment source: ddfffb21e0e008a3bbffc010ed582d31d30a1797
- Full rendering source trees match between those two reviewed deployment commits; runtime compatibility still needs tests.
- Historical registry v1 stays unchanged. Registry and ATVisualPrimitives hashes match the catalog; ATArchitecturePrimitives expected 54203dca0680da3f80ccb10e9cf3868378192778, observed 26e6af031e1413e44955d40bf6147d199e89a02c.
- Drift introduced by 3e18e155d0bf8f0a06d0e6b95624f7a384faecd7 (optional hidePrimaryPacket on ATBackendNode). Five other exports in the same file are unchanged in the reviewed patch. This is not a regression-test pass.

This proposal makes the existing batch manifest select the fixed source commit for EP005, while preserving legacy main behavior for other episodes. It deliberately does NOT accept the new blob hash or change the historical catalog, so the existing fail-closed check remains blocked. No user-supplied branch or commit is trusted; no fallback to main for EP005. Existing Git pin digest contains the exact commit. No provider dispatch. The branch provenance field describes the source branch, not the current head of the new development branch.

Remaining acceptance:
1. Run existing Java tests and two new dependency tests with an authorized Maven/Java21 runner. Test manifest integration and compare actual pinned evidence; no invented PASS.
2. Review regression impact of hidePrimaryPacket, verify protected render continuity and approve a versioned EP005-specific catalog snapshot; use the approved snapshot consistently for asset decisions and the manifest fingerprint, not just an overwritten hash.
3. Review all other handoff paths (including Codex Cloud) for main assumptions before use. Verify actual generated source and deployment commit separately; a baseline pin is not a render artifact pin.
4. Only after Director review, controlled build and deployment approval, integrate this change. Do not edit earlier locked source or use GitHub Actions. Keep provider disabled; do not make paid calls.
5. Voice preparation may proceed independently; use the locked EP005 v0.3 narration and 96 semantic anchors. Actual measured alignment must come from the selected voice takes.
