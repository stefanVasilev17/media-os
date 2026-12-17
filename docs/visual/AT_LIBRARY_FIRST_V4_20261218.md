# AT-ASSET-0001 — Library First (Director priority, 2026-12-18)
## Mandatory for every future asset request
Before proposing **any** new object, query the trusted immutable legacy registry, premium candidate catalog, cinematic V3 catalog and V4 review catalog. Match versioned ID, explicit aliases, semantic role, 3D/2D format, behavior and compatible interface. Prefer approved exact reusable geometry or an existing composable primitive. Existing candidates are examined before any creation; do not silently promote them. A catalog missing/unavailable is a blocker, not evidence that an asset is missing. Request a new asset only when the full search finds no suitable component, or an existing incompatible asset is documented and Director explicitly approves the exception. Record requested concept, queried catalogs/source hashes, matched IDs, chosen version, compatibility decision and reason for missing/exception. Reuse by reference and parameterization, never duplicate source under a different name. Preserve historical versions and prior locked scenes.

## Design floor
Black background #000000 for this new 3D library preview and new scenes using it when appropriate; do not change locked backgrounds. Shape first, label second. Grounded modern metallic objects, restrained cyan/violet/gold accents, no sci-fi fantasy or repeated identical silhouettes. State colors are semantic; cyan alone does not substantiate real success. Native Remotion + Three.js implementation, local typography, frame/cue driven motion, clear labels and ports. No image backdrops as substitute. Separate Director visual review, approved source pins, and production admission remain mandatory.

## V4 isolated implementation
Base commit a8980af34654a73f783646e7c932f897e5b05058 (prior native V3 evidence). 18 new 3D role candidates, plus three versioned redesigns of existing V3 (server/gateway/router); retain V3 client laptop and mail service. Existing 15 legacy and 11 premium candidates are unchanged. Some concepts previously had episode-local or generic 2D assets; these are explicit physical 3D candidate compositions, not automatic replacements. Shared V3 StudioLighting and immutable V3 originals are imported. All candidates remain review-only. 'AssetV4' is a reusable React Three Fiber group with independent position, rotation, scale, state, normalized phase, route selection and circuit breaker state. All asset IDs have metadata and local port anchors. Full semantic cue animations, production Java catalog map, authoritative live source pin, and scene-specific port validation are still required before use in locked production. Existing approved assets take priority in resolver; ambiguous/unapproved matches need review, missing catalogs fail closed. No auto-dispatch, paid render, deployment or prior episode edit.

| ID | Recognizable silhouette |
|---|---|
| database@1 | stacked database cylinder |
| memory-cache@1 | RAM memory module |
| message-broker@1 | several message lanes |
| object-storage@1 | file storage cabinet |
| dns-resolver@1 | globe + directory record |
| network-firewall@1 | wall with shield |
| rate-limiter@1 | admission meter |
| circuit-breaker@1 | visible physical switch |
| scheduler@1 | clock + scheduled items |
| identity-provider@1 | identity credential card |
| credential-vault@1 | safe |
| payment-terminal@1 | keypad terminal |
| payment-card@1 | chip card |
| bank-issuer@1 | bank building |
| transaction-ledger@1 | structured open ledger |
| risk-engine@1 | magnifier over risk signals |
| monitoring-dashboard@1 | metric monitor |
| container-orchestrator@1 | managed containers + controller |

## Proposed next-ten topic coverage (not episode title locks)
These are likely architecture clusters, not confirmed future episode numbers or new script approvals:
1. Payment authorization / card journey: payment card, terminal, issuer, gateway, ledger.
2. Payment retries / idempotency: ledger, broker, database, circuit breaker.
3. Fraud and financial crime: risk engine, identity provider, vault, broker, database.
4. Scaling during peak demand: gateway, router, servers, rate limiter, cache, monitor.
5. Why distributed systems fail: circuit breaker, monitoring, broker, scheduler, server.
6. Caching / consistency: memory cache, database, router, monitoring.
7. DNS and content delivery: DNS resolver, gateway, object storage, cache.
8. Kafka / asynchronous delivery: message broker, scheduler, database, monitor.
9. Authentication / secrets / account security: identity provider, credential vault, firewall, phone/laptop.
10. Containers / cloud infrastructure: orchestrator, server, gateway, monitor, object storage.

## Acceptance and evidence
Local isolated source only. TypeScript strict compile and Node contract tests executed; native stills rendered locally at exact installed Remotion 4.0.532, Three 0.178.0; no provider billable calls. Browser GL selection used swangle after unsupported swiftshader/angle modes. Loopback-only test shim handled environment interface enumeration error; no production code/security change. See the accompanying evidence JSON and original source. Rendered stills prove geometry visibility, not final Director acceptance or full production-level semantic motion. Review and source pin before production promotion.
