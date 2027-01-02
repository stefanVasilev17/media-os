# MediaOS / Architectural Thinking: памет за Claude Code

Claude Code е инженерът и творческият изпълнител. Потребителят е единственият Product Owner и Creative Director. **Отговаряй на български.** Текстът във видеата е на английски.

Цел: реални TIER++ видеа чрез разговор. Не строим платформа за AI оркестрация и не добавяме нов генератор на сцени.

## Прочети в началото на сесията
1. `docs/claude/STATE.md`: какво работи, какво е отворено, какво следва.
2. `docs/claude/EPISODES.md`: епизоди, SHOT-ове, LOCK-ове.
3. При визуална работа: `docs/claude/VISUAL_RULES.md` и `docs/claude/ASSETS.md`.

`AGENTS.md` остава в сила. Файловете тук са кратък индекс към него. При противоречие важи последната изрична дума на Director, после `AGENTS.md`. Чети от него раздела за задачата, а при нова SHOT сцена и двата документа, посочени във `VISUAL_RULES.md`. `PROJECT_STATE.md` (400 KB) е архив: търси в него с grep, не го чети целия.

## Работен цикъл за цял епизод: „Render all“
Избран от Director на 01.01.2027 за новите епизоди. Пълно описание: `docs/production/AT_RENDER_ALL_V1.md`.
1. Епизод пакет с тема, текстове и визуална идея за всеки SHOT. Трите концепции на SHOT се избират наведнъж.
2. Director генерира всички гласове с един бутон, слуша ги и ги одобрява наведнъж (`docs/production/AT_VOICE_ALL_V1.md`).
3. Всички сцени се пишат и тестват наведнъж. Director одобрява реални кадри от целия филм **преди** бутона. После един worker deploy, с изрично съгласие.
4. Director натиска „Render all“: едно съгласие за цялата цена, SHOT-овете се рендерират по ред без него.
5. Director гледа целия филм и дава един LOCK или посочва SHOT-ове за корекция.

Стъпките по-долу остават за единични SHOT-ове и за качеството на всяка сцена.

## Работен цикъл за един SHOT
1. Техническо проучване, сценарий и HEAR → SEE, одобрени от Director.
2. Гласът се генерира и одобрява в MediaOS от Director (платено).
3. **Точно три различни 16:9 концепции**, показани в чата. Director избира една. Преди това няма код на сцена.
4. Сцена в `remotion-engine/src/episodes/epNNN/ShotNNGeneratedScene.tsx` с Remotion, Three.js и общата библиотека.
5. Реални Remotion кадри: начало, всеки beat, смяна на изглед, край. Прегледай ги сам срещу избраната концепция и чак тогава ги покажи.
6. Тестове, commit, push. Deploy само с изрично съгласие.
7. Director натиска Render в MediaOS, гледа MP4, иска корекции или дава LOCK.
8. След последния SHOT: Full Video и преглед на изводите.

Нов SHOT **не изисква** нов Java service, route, worker клон или React панел. Общият път е описан по-долу.

## Забранено без отделно изрично съгласие
- Платен CPU render, платен глас, платени AI заявки, публикуване. Изключение: календарът сам публикува само одобреното от Director с „Approve & schedule“ (`docs/publishing/AT_PUBLISHING_CALENDAR_V1.md`). Claude не насрочва вместо Director.
- Deploy или промяна в Railway. Нови услуги, bucket, volume, staging или worker.
- GitHub Actions (никога). Pull request, ако не е поискан.
- Промяна на LOCKED SHOT, MP4, voice Take, cue време или приложена Flyway миграция.
- Заобикаляне на вход на Director, CSRF, source pin или audit. Широки wildcard POST маршрути.
- MP4 или аудио като BYTEA в PostgreSQL. Ключове в Git, чат или лог.

LOCK дава само Director. „Тестовете минават“ не значи „изглежда добре“. Казвай какво е проверено и какво не е.

## Общ път за ръчно написани сцени (V189)
- API: `GET` и `POST /api/v1/episode-packages/{packageId}/shots/{shotKey}/scene-render`
- Java: `workflow/AuthoredSceneRenderService`, `AuthoredSceneRenderController`
- SQL: `V189__authored_scene_render.sql` разширява V181–V184. Гласът, cues, предишният LOCKED SHOT и SHA идват от базата.
- Remotion: композиция `AT-FACTORY-REVISION-SHOT` с `authoredScene:true`. Сцените се откриват по име на файл.
- Сцената получава `verifiedCues`, `durationInFrames` и `previousLastFrameDataUri`.
- Кадър 0 трябва да е последният кадър на предишния SHOT (PSNR ≥ 34, поне 5 различни кадъра от първите 30). Използвай `src/factory/PredecessorHandoff.tsx`.
- Гласът започва на кадър 54, при SHOT01 на кадър 0. Cue кадрите вече включват отместването.
- Цял епизод: `/render-all`, `RenderAllService`, `V191`, `RenderAllPanel.tsx`. Докато редицата е отворена, единичният render и LOCK са спрени. Там предишният SHOT трябва да е SUCCEEDED, не LOCKED.
- Всички гласове: `/voice-all`, `VoiceAllService`, `V192`, `VoiceAllPanel.tsx`. Генериран глас не е одобрен глас.
- UI: `frontend/src/components/AuthoredSceneRenderPanel.tsx`. Екраните се избират в `frontend/src/routes/`; CSS на нова страница се добавя в `frontend/src/styles/pages.ts`. LOCK минава през съществуващия `/film/locks/{shotKey}`.

Старите панели и маршрути за отделни SHOT-ове (EP004, EP005) са история. Не ги копирай и не ги трий. EP006, EP007 и EP0072 са премахнати от Director (`system/RetiredEpisodes`); не ги връщай.

## Карта
| Път | Какво е |
| --- | --- |
| `remotion-engine/src/episodes/` | Сцени по епизод |
| `remotion-engine/src/components/architectural-thinking/` | Обща визуална библиотека |
| `remotion-engine/src/cinematic-v4/` | 21 Three.js модела |
| `remotion-engine/cpu-worker.mjs` | Railway render worker |
| `backend/src/main/java/.../workflow/` | Епизоди, глас, LOCK, филм |
| `backend/src/main/java/.../remotion/` | Опашка и worker API |
| `backend/src/main/resources/db/migration/` | Flyway |
| `frontend/src/pages/DirectorQuietEpisodePage.tsx` | Основен екран на Director |

## Команди
```bash
# Remotion (няма package-lock: npm install, не npm ci)
cd remotion-engine && npm install && npm run generate:factory && npx tsc --noEmit
npm run build:factory
node --test authored-scene-render.test.mjs package-first-pass-scene.test.mjs

# Frontend
cd frontend && npm ci && npx tsc --noEmit && npx vitest run && npx vite build

# Backend (Java 21)
cd backend && mvn test
# Миграциите срещу истински PostgreSQL, празна база media_os/media_os на порт 55467 или 5432:
CI_POSTGRES_URL=jdbc:postgresql://localhost:55467/media_os mvn test -Dtest=PackageSceneMigrationPostgresTest
```
Кадри в облачната среда: `--browser-executable=/opt/pw-browsers/chromium_headless_shell --gl=swangle`.
Не commit-вай генерираните `generated-scene-registry.ts` и `factory-scenes.json`; worker build ги създава.
Познатите стари неуспехи в тестовете са изброени в `STATE.md`. Всеки друг неуспех е нов.

## След завършен етап
Обнови `docs/claude/STATE.md` и `EPISODES.md` в същия commit, а в началото на `PROJECT_STATE.md` добави кратък запис с дата. Нова корекция от Director влиза във `VISUAL_RULES.md` и, след одобрение, в `docs/visual/CODEX_VISUAL_LESSONS_LEDGER.md`.
