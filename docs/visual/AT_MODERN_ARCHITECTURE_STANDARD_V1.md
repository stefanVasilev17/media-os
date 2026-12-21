# Architectural Thinking — Modern Architecture Standard V1

## TOP PRIORITY — Director-approved modern architecture: Three.js + premium glass + reference fidelity (AT-VIS-0025, 2026-12-16)

**Decision:** GLOBAL, DIRECTOR APPROVED, 2026-12-16 (Sofia). Applies to future SHOTs, concept prototypes, Remotion implementation, reusable components and requested redesigns. This is a style/workflow rule; prior media and locks are immutable.

**Director instruction (verbatim):** “много добре изглежда. Запиши ги като ново приоритетно правило заедно с three.js! Искаме модерна архитектура!”

**Context:** EP0072 SHOT03 V2 was easier to understand, but the Director identified the flat rectangles and font as PowerPoint-like and specifically complained that the generated concepts and real Remotion frames differed even in their colors. The approved direction is grounded premium modern architecture, not extra decoration. The SHOT03 V3 implementation is source commit `169dee3ddd7a7dce243d3aba7446ed375701b2e3`; its production visual QA and actual V3 MP4 acceptance are not implied by this style decision.

## 1. Required visual grammar
- Use Three.js with Remotion for physical hardware, chips, cards, servers, storage, network equipment, meaningful tokens and spatially grounded components when they contribute to comprehension. Use stable geometry, meaningful dimensions, realistic materials, restrained bevels, contact shadows, lighting and camera motion. Do not force 3D onto every label or diagram; a premium screen-space component is preferable when it is clearer.
- Combine the Three.js world with premium, independently animated glass UI components: layered depth gradients, restrained edge highlights, soft shadows, rounded geometry, meaningful icons, readable spacing and a consistent type system. Avoid generic flat slide boxes, uniform neon outlines, arbitrary particles, gratuitous glow, sci-fi dashboards, meaningless plinths, overly complex layouts and long explanatory paragraphs.
- Prefer a modern geometric typeface: Manrope Variable is the current approved direction's default implementation, locally bundled with explicit font loading and no silent platform fallback. Vary size and weight by hierarchy; use clear English labels, short phrases, adequate safe margins and readable contrast. Do not change fonts inside previously locked shots.
- Use the reference-calibrated palette below as a starting point for the current premium style. Actual approved per-shot references take precedence where deliberate changes are requested. Preserve previously established semantic traffic colors and state semantics: a hue must communicate a real state, not invent success or failure.

| Token | Reference starting value |
| --- | --- |
| Background | `#000911` |
| Glass highlight | `#143243` |
| Glass surface | `#03121D` |
| Glass base | `#03151F` |
| Electric cyan | `#27DCE7` |
| Active check | `#20E6E7` |
| Warm gold | `#FFD078` |
| Primary text | `#F5FAFC` |
| Secondary text | `#BCD3E4` |

## 2. Component-first implementation
Use the current reviewed shared source candidates `remotion-engine/src/components/architectural-thinking/ATPremiumGlassV1.ts` (material, typography tokens, glass panels, icons and amber pill) and `ATPremiumTypographyGate.tsx` (font-loading gate). Reference source: `169dee3ddd7a7dce243d3aba7446ed375701b2e3`. Reuse the existing Three.js premium housing, camera, ports, routing and state primitives listed in [the component library](../engineering/AT_PREMIUM_COMPONENT_LIBRARY_V1_20261202.md). Do not silently replace locked sources, introduce unrelated dependencies or claim these candidates are already catalog-registered or universally visual-LOCKED. Version new shared behavior rather than modifying historical visual outputs.

## 3. Reference-to-render contract
1. Follow the mandatory three-prototype gate for new shots. Present real 16:9 images; obtain the Director's explicit selection before code. The current rule is not blanket approval of all future prototypes.
2. Before implementation, record the selected reference's identity, composition, geometry, material properties, palette, actual font family/weights, safe label bounds, semantic motion and cue mapping. Use those exact design values in source; record any deliberate deviation and why. Preserve the reference image where authorized, with its source/hash. A static image is not a replacement for independently animated Remotion components.
3. Build the actual Remotion composition. Verify fonts loaded, stable objects, meaningful ports/paths, safe label geometry, color/material depth and motion aligned to narration. Include actual native stills at the opening/seam, each principal beat, important transitions and closing hold. Compare the actual frames side by side with the approved reference; inspect readable labels, color hierarchy, geometry, materials and clarity. Record evidence (source SHA, frame indices, preview hashes and test outcomes). Pixel thresholds and build success are useful technical evidence, not proof of aesthetic equivalence.
4. Distinguish **concept approved**, **source implemented**, **native build verified**, **actual native visual preview reviewed**, **ready for render**, **rendered MP4 reviewed**, and **Director LOCKED**. Do not present concept art or a hand-drawn mock as a native frame. Do not claim visual fidelity or ready-to-render if mandatory native checks/inspection are missing. Actual final MP4 judgment and lock belong to the Director.
5. Preserve narration, selected voice bytes, approved cue timing, previous locked frame/seam, security/ownership and production admission gates. Existing Railway Dockerfile build and source-pinned deploy only; no GitHub Actions. No new infrastructure, paid TTS, automatic production render or publication by virtue of this rule.

## 4. Comprehension
One main idea at a time. Make the architecture living and causal: reveal or move only the components that explain the spoken mechanism, use the actual data path, separate local verification from system authorization, retain readable holds and preserve recognizable world identity. Visual richness must support engineering clarity; more panels and motion are not a quality metric. No audience-facing internal build or review metadata.

## 5. Scope and evidence
This rule supplements the existing Visual Constitution, Visual Lessons Ledger, three-prototype protocol and Premium Component Library. It takes priority over flat slide-like approximations, not over factual accuracy, existing locks, safety or Director approval. EP0072 SHOT03 V3 is the source example, not a claim that its actual production video has been visually accepted. At rule creation the V3 backend and worker deployments were still BUILDING. No deployment is required for this documentation-only decision.
