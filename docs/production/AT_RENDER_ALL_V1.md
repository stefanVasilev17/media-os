# Render all V1

Един бутон рендерира всички SHOT-ове на епизода по ред. Director одобрява цената веднъж, гледа целия филм накрая и дава един LOCK. Одобрено от Director на 01.01.2027.

## Ред на работа
1. Епизод пакет: тема, текстове, визуална идея за всеки SHOT. Концепциите (три на SHOT) се избират наведнъж.
2. Director генерира, слуша и одобрява всички гласове в MediaOS (`AT_VOICE_ALL_V1.md`).
3. Claude пише и тества всички сцени, показва реални Remotion кадри от целия филм. След одобрение: един worker deploy, с изрично съгласие.
4. Director: раздел Full Video, „I approve the paid render“, „Render all“. Страницата може да се затвори.
5. Director гледа SHOT след SHOT и натиска „LOCK the whole film“ или казва в чата кой SHOT да се поправи.

Claude не натиска бутона и не дава LOCK.

## Правила
- Бутонът се включва само когато всеки нелокнат SHOT има одобрен глас с проверени cues и сцена в текущия worker.
- Един render наведнъж, по ред. Следващият тръгва, когато предишният е SUCCEEDED. LOCK не е нужен.
- Съгласието пази точния списък SHOT-ове, гласове, worker commit и максимум кадри. Базата не позволява втори платен render на същия SHOT със същото съгласие.
- При провал, сменен глас, текст или worker, или пълно място редицата спира. Готовите MP4 остават. Ново плащане има само след ново съгласие.
- Временна грешка се опитва отново 24 пъти поред (около 2 минути), после редицата спира с обяснение.
- „Stop“ не прекъсва SHOT-а, който вече се рендерира.
- Корекция: новата сцена се качва на worker, SHOT-ът се избира и се рендерира отново. Следващият SHOT се повтаря само ако преходът вече не съвпада: последният кадър на новия срещу първия кадър на следващия, PSNR под 34.
- LOCK важи само за точно тези MP4, които са на екрана. После филмът се сглобява без ново кодиране.
- „Continue SHOT by SHOT instead“ връща стария начин. Нищо не се трие.
- EP001–EP005 и завършените филми не използват този път.

## Код
- API: `GET` и `POST /api/v1/episode-packages/{packageId}/render-all`, `POST …/stop`, `…/close`, `…/lock`.
- Java: `workflow/RenderAllService`, `RenderAllController`, `RenderAllTransition`. Заявката за render минава през `AuthoredSceneRenderService`.
- SQL: `V191__render_all.sql`. Таблици `render_all_run`, `render_all_shot`, `render_all_handoff`; view `first_pass_shot_selection`.
- UI: `frontend/src/components/RenderAllPanel.tsx`, `frontend/src/lib/renderAll.ts`.
- Настройка: `MEDIAOS_RENDER_ALL_POLL_MS` (по подразбиране 5000). Нови ключове не са нужни.
- Тестове: `RenderAllPostgresTest` (иска `CI_POSTGRES_URL`), `RenderAllTransitionTest` (истински ffmpeg), `renderAll.test.ts`.
