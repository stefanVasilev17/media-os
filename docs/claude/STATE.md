# Състояние

Обновено: 2026-12-31

## Клонове
- Production rollback: `56bd4948b087b9ee7e8e44401376127428e9225d` (V187). Не го премествай.
- Работен клон на Claude Code: `claude/exciting-cori-pi80ns`, върху V187.
- `candidate/autonomous-deepseek-studio-ex01` (PR #447, чернова) е отделна линия с `V188`. Не е слят тук.
- `main` изостава с 280 commit-а. Не е production.

## Готово в клона, НЕ е deploy-нато
Общ път за ръчно написани сцени: V189, service, controller, маршрут, worker проверка, панел. Описание в `CLAUDE.md`.

Проверено на 2026-12-31:
- V1→V189 върху празен PostgreSQL 16. Целият цикъл в теста: заявка, поемане от worker, глас, предишен SHOT, готов MP4, LOCK, източник за Full Video.
- Реален локален render на пробна сцена през същата композиция: 64 кадъра, 1920×1080, 30 fps. Връзка с предишния кадър: PSNR 37.2 dB при праг 34.
- Factory bundle, frontend build и TypeScript.

Не е проверено: Docker build в Railway, миграция върху production данните, истински глас и истински LOCKED MP4.

## Преди deploy
1. Съгласие от Director и решение кой го прави.
2. Провери последната Flyway версия в production. Ако `V188` от другия клон някога влезе след V189, трябва нов номер.
3. Провери SHA на работещия worker. Последният записан успех е `e9642d7`, а backend е на `56bd494`.
4. Backend и worker се качват от един и същ commit.

## Познати стари неуспехи (същите и на чист V187)
- Remotion `tsc`: `ep001/.../Shot10SessionCreationPresentationV8.tsx(198,48)`. Файлът е защитен.
- Backend: `RevisionRenderIntegrationTest.cpuClaimRejectsFinalCompositionAndFailsClosedWithoutPrivateStore`.
- Frontend vitest: 4 теста в `DirectorQuietEpisodePage.test.mjs` и 3 файла, които не се зареждат (`DirectorShotChat.history`, `universalSceneChatMode`, `PackageShotWorkspace.contract`).
- Remotion Node: 2 от 780 теста, във файловете `ep003-shot08-sharding-v3-p0`, `shot02-render-contract`.

## Блокирано
- Първият render на нова сцена чака deploy на V189 (виж „Преди deploy“).

## Следва
EP0072 SHOT05: Director отхвърли концепции A, B и C (31.12.2026). Чакат избор три анимирани проби: D (галактика от 617 цифри), E (графика извън панела), F (карта и публично число). Кодът е в `remotion-engine/concepts/ep0072-shot05/v2/`, извън регистъра на сцените. SHOT04 е LOCKED и се пипа само с изрично искане за нова версия.
