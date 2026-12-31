# Визуална библиотека

Пътищата са спрямо `remotion-engine/`. Търси тук преди да правиш нов обект. Не променяй обект, използван в LOCKED SHOT; направи нова версия.

## Three.js модели V4
`src/cinematic-v4/Asset.tsx` → `<AssetV4 id="..." state="quiet|active|success|waiting|failure" phase={0..1}/>`. Портове: `localPorts(id)`. Каталог: `src/cinematic-v4/catalog.ts`.

| Област | Модели |
| --- | --- |
| Изчисления | `enterprise-server@4`, `container-orchestrator@1` |
| Мрежа | `network-gateway@4`, `traffic-router@4`, `dns-resolver@1` |
| Данни | `database@1`, `memory-cache@1`, `object-storage@1` |
| Асинхронни | `message-broker@1`, `scheduler@1` |
| Сигурност | `network-firewall@1`, `identity-provider@1`, `credential-vault@1`, `risk-engine@1` |
| Устойчивост | `rate-limiter@1`, `circuit-breaker@1` |
| Плащания | `payment-terminal@1`, `payment-card@1`, `bank-issuer@1`, `transaction-ledger@1` |
| Наблюдение | `monitoring-dashboard@1` |

В каталога моделите са със статус `NATIVE_REVIEW_CANDIDATE`: могат да се ползват, но видът им се одобрява в конкретния SHOT.

Само във V3 (`src/cinematic-v3/PremiumAssets.tsx`): `client-laptop@3`, `mail-service@3`.

## Премиум компоненти
В `src/components/architectural-thinking/`:
| Файл | Съдържание |
| --- | --- |
| `ATPremiumGlassV1.ts` | Палитра, фон, `glassPanel`, `premiumText`, `premiumAmberPill`, икони |
| `ATPremiumTypographyGate.tsx` | Зареждане на Manrope |
| `ATPremiumVisualsV1.tsx` | Корпус, камера, порт, възел, `ATDataTokenV2`, `ATTrafficPathV3`, `ATPortRouteV1`, pipeline за проверка, records, audit stream, state track, `ATProjectBoundsV1` |
| `ATPremiumBehaviorV1.mjs` | Детерминистични правила за маршрути, проверка и състояние |
| `ATPremiumPaymentAssetsV4.tsx` | V4 обекти за плащания и `StudioLighting` |

Други: `src/cinematic-v3/StudioLighting.tsx` (светлина и текстури), `src/factory/PredecessorHandoff.tsx` (начален кадър от предишния SHOT).

## Готови светове за справка
- EP004: `EP004Shot12ProductionWorld.mjs`, `EP004Shot14ProductionWorld.mjs`
- EP005: `src/episodes/ep005/PremiumConsole.tsx`, `PremiumCache.tsx`
- EP0072 (карта и терминал): `src/episodes/ep0072/PaymentHardware3D.tsx`, `PremiumPaymentWorld.tsx`
- EP0072 SHOT04, заключен вид: `premium-reference-v8/Shot04SimpleProof.tsx`

## Стар регистър
`backend/src/main/resources/episode-production/remotion-reusable-assets-v1.json`: 15 примитива от EP001, от които 12 LOCKED и 3 за преглед.
