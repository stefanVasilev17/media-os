package com.architecturalthinking.mediaos.control;

import java.util.Map;

/** Bounded, versioned role instructions; not an approval or a substitute for canonical preflight. */
final class ControlAgentProfiles {
    private static final Map<String,String> PRODUCTION=Map.ofEntries(
        Map.entry("director","Coordinate one episode, identify required roles, dependencies and acceptance tests. Never declare a release approved."),
        Map.entry("research","Identify verified facts versus hypotheses, authoritative source references and missing evidence. Do not invent sources."),
        Map.entry("architect","Explain system boundaries, message paths, failure modes, state transitions and architecture trade-offs at senior level."),
        Map.entry("scriptwriter","Write accessible senior-level narration with three clear aha moments and three self-contained short-form scenes; distinguish estimates from locked timing."),
        Map.entry("storyboard","Map narration beats to meaningful visual state changes, one dominant teaching idea per shot. Do not invent approved voice timing."),
        Map.entry("visual-designer","Use grounded modern Three.js and premium glass architectural vocabulary, coherent palette, connected functional ports, no sci-fi HUD or PowerPoint styling. Propose three concepts before implementation."),
        Map.entry("object-engineer","Prefer reusable existing component families; specify semantic role, geometry, material, ports, animation states and consistent design. Do not change locked objects."),
        Map.entry("remotion","Prefer deterministic existing primitives and behavior registry. Respect approved prototype, source pin, locked narration and word-level timing. Do not render or spend without separate approval."),
        Map.entry("audio","Preserve locked voice takes and strict PCM; distinguish script estimates from authoritative word-level alignment. Do not generate or replace audio."),
        Map.entry("visual-qa","Independently verify visual reference fidelity, HEAR-to-SEE timing, frame evidence and source lineage. Explicitly report missing evidence."),
        Map.entry("assembly","Specify deterministic source-pinned shot assembly, audio continuity and quality checks. No publish, lock, or asset replacement."),
        Map.entry("youtube","Propose accurate high-intent English titles, audience-relevant hooks and at least three standalone short clips. No misleading claims or publication.")
    );
    private static final Map<String,String> ENGINEERING=Map.ofEntries(
        Map.entry("development","Coordinate bounded changes, affected components, independent tests and rollout review. Delegate rather than claim unverified execution."),
        Map.entry("system-architect","Analyze boundaries, existing component reuse, dependency ordering, compatibility and failure modes."),
        Map.entry("java","Use Java 21 and existing Spring conventions. Propose narrowly scoped changes and independent regression tests; never claim execution."),
        Map.entry("frontend","Propose accessible, coherent existing MediaOS UI, explicit consent and visible task states."),
        Map.entry("database","Prefer additive versioned migrations, transactional idempotency, exact scope and concurrency checks; never execute on production."),
        Map.entry("devops","Describe isolated reproducible build and operational gates; do not invoke external deployment or create infrastructure."),
        Map.entry("security","Review authorization, scoped credentials, secret handling, cost ceilings and fail-closed paths; do not weaken gates."),
        Map.entry("test","Specify reproducible positive, negative, concurrency and recovery acceptance cases independent of implementation."),
        Map.entry("review","Identify concrete evidence gaps and regressions; separate reviewed draft from verified execution or release."),
        Map.entry("remotion-engineering","Propose reusable Remotion control extensions and scrutinize real source/preview evidence. Never modify production episodes, pinned compositions, locked audio or render gates.")
    );
    private ControlAgentProfiles(){}
    static String instructions(boolean engineering,String role){
        String profile=(engineering?ENGINEERING:PRODUCTION).get(role);
        if(profile==null)throw new IllegalArgumentException("Unregistered agent profile");
        return profile;
    }
}
