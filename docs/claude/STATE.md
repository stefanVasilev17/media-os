# Състояние

## EP006, EP007 и EP0072 са премахнати (в production от 02.01.2027, по съгласие на Director)
Поискано от Director на 02.01.2027. Подробности за епизодите: `EPISODES.md`.
- Изтрити: собствените им услуги, контролери, тайминги, екрани и тестове, старият чат за EP007 SHOT06 и планирането с AI за EP0072. Около 8 000 реда по-малко.
- `system/RetiredEpisodes` е единственото място със списъка. Ползват го списъкът с епизоди, календарът, общият render, „Render all“, гласовете, импортът и опашката на worker-а. Страницата има същия списък в `lib/episodeHomeFeed.ts`.
- Запазените видеа остават частни и се отварят само от собственика си.
- Без миграция и без промяна в worker-а. Нищо в базата или bucket-а не е изтрито.
- Нарочно остава: сцените в `remotion-engine`, старият път за възстановяване на EP0072 SHOT04 в `control/` и `ReviewedSceneRenderService` (вързан е за общия редактор на сцени и за приложени миграции) и EP006 пакетът, с който се проверява импортът.
- Проверено локално: целият backend, страницата и remotion тестовете дават само познатите стари неуспехи; `RetiredEpisodesPostgresTest` проверява списъка, опашката, отказа за render и LOCK и достъпа само за собственика. Не е проверено върху данните от production.
- Предишен backend: **`f28e2901-61d6-4f25-8a42-804b5744ec8f` SUCCESS от `acf8cafb903bd68adb41e414b584a351cccb896c`**, 02.01.2027 15:30 UTC (схема V192, без миграция). Idle проверка PASS, health UP, API без вход връща 401, старите екрани ги няма. Worker `8f2d766d` не е пипан и се свързва. Връщане назад: `ff036f5fcf9d82bc1894e47039e577887859ca0d`, заедно с двата SHA в pre-deploy командата.
- **Окончателно изтриване на файловете: одобрено по принцип от Director на 02.01.2027, след като види точния списък.** В production от 02.01.2027: Settings → „Files of removed episodes“ (`RetiredMediaService`, `RetiredMediaController`, `RetiredMediaPanel.tsx`). Показва всеки MP4 и глас с размер и LOCK. Трие само показания списък (SHA на списъка), само файлове с непроменен SHA и размер и само ако друг епизод не ги ползва. Записите в базата остават. Без миграция.
- **Сегашен backend: `85ac32fc-77c8-4b2a-963d-51eade12c28e` SUCCESS от `6b9ba02217e94c70d9743a62c09a6b307d0a25c9`**, 02.01.2027 15:38 UTC (схема V192). Idle проверка PASS, health UP, списъкът без вход връща 401. Връщане назад: `acf8cafb903bd68adb41e414b584a351cccb896c`, заедно с двата SHA в pre-deploy командата.
- Не е проверено: изтриване в истинския bucket. Чака: Director преглежда списъка в Settings и натиска „Delete files“.

## Почистване на кода, памет и скорост (в production от 02.01.2027, по съгласие на Director)
Поискано от Director на 02.01.2027. Без нова миграция, без промяна в сцени, LOCK, гласове, MP4, адреси на API или платени стъпки.
- **Един контролер вместо много.** Глас и предишно видео за worker: `remotion/WorkerShotMediaController` (каталог `DedicatedShot`) вместо 70 класа. Render на SHOT-ове със собствена услуга: `workflow/DedicatedShotRenderController` вместо 37. Адресите са същите, а списъкът с разрешени POST пътища в `EpisodeFactoryDirectorRoutes` не е пипан.
- **EP004 SHOT06–15**: общите проверки са в `workflow/Ep004ChainedShotRender`, всеки SHOT описва само своите данни.
- **Допускане до платен render**: таблица `remotion/PreviewContract` вместо 34 метода.
- Разделени са `RemotionCpuWorkerController.claim`, `GlobalCreationPreflightFilter`, `WorkloadRoute` и `EpisodeDirectorOverviewController`.
- **Страница**: екраните се зареждат при отваряне (`frontend/src/routes/`). Стиловете остават общи и в същия ред (`frontend/src/styles/pages.ts`): нов CSS на страница се добавя и там. Файловете в `/assets` се пазят в браузъра, `index.html` не.
- **Версии на пакети**: `frontend/package.json` вече няма `latest`, има `package-lock.json`.
- **Памет**: `-XX:+UseSerialGC` в `docker-entrypoint.sh`, сменя се с `MEDIA_OS_JAVA_OPTS`. Проверката на SHA за MP4 е поточна, общият преглед не тегли аудио.
- **Фонова работа**: махнати са 19 периодични проверки на заключени SHOT-ове. Скрит таб не пита сървъра.
- **База**: 463 MB от 5000 MB, от тях 328 MB са трите финални филма EP001–EP003 в `remotion_render.video_data`. Местенето им в bucket иска съгласие от Director. След deploy дневният лог изброява осемте най-големи таблици.
- Проверено: старият и новият код са сравнени с еднакви входове (заявки, права, допускане, готовност на SHOT, поемане от worker) без разлика; 24 екрана стар/нов изглеждат еднакво с примерни данни.
- Не е проверено: истински render и екраните с данните от production.
- **Първи опит за deploy, 02.01.2027** (`2c409b95-954b-482e-b96e-b150cc5c249f` от `aca8f295`, по съгласие на Director): FAILED в build-а, преди пускане. Production остана на `545edb9`, а pre-deploy командата е върната на същия SHA. Причина: `frontend/package-lock.json` беше създаден при налична `node_modules` и нямаше файловете за Alpine (`musl`). Поправено: същите версии, всички платформи.
- `package-lock.json` се обновява само в празна папка без `node_modules`: `npm install --package-lock-only`. После провери, че съдържа `@rolldown/binding-linux-x64-musl`.
- **Backend в production: `637e4769-21af-4eb9-be5c-c2276a487947` SUCCESS от `ff036f5fcf9d82bc1894e47039e577887859ca0d`**, 02.01.2027 15:01 UTC (схема V192, без миграция). Idle проверка PASS, health UP, файловете на страницата се кешират, API без вход връща 401. Worker `8f2d766d` от `9fc0d9b4` не е пипан и се свързва. Връщане назад: `545edb9bbbedc1f70ca4a84c4fcf84a5515b7b6a`, заедно с двата SHA в pre-deploy командата.
- Чака преглед от Director: екраните след вход.

## „Generate all voices“ (в production от 02.01.2027, по съгласие на Director)
- Предишен backend: `2e4ff9df-5daf-4553-94ce-8c7b6699bd0d` SUCCESS от `545edb9bbbedc1f70ca4a84c4fcf84a5515b7b6a` (схема V192). Idle проверка PASS, миграция V192 приложена, health UP, страницата съдържа новия екран, API без вход връща 401. Worker `4253f09c` от `7b798888` не е пипан и се свързва. Връщане назад: `5a7f709a88ca095ef6238ea8e3f3aaaaaf98cdc1`, заедно с двата SHA в pre-deploy командата.
- Един бутон за всички липсващи гласове и едно общо одобрение след слушане. Поискано и одобрено от Director на 02.01.2027. Описание: `docs/production/AT_VOICE_ALL_V1.md`.
- Нова миграция `V192`. Само backend и страница. Worker-ът не се променя.
- Проверено локално: пълен backend тест (само познатият стар неуспех), V1→V192 на празен PostgreSQL 16, и цялото приложение с браузър: истински импорт на `EP009_package.json`, 12 гласа, отказ за лимит, продължаване, предупреждение за отрязан край, втори Take, общо одобрение. ElevenLabs и bucket бяха локални заместители.
- Не е проверено: истински ElevenLabs глас през новия път и праговете на звуковата проверка върху истинска реч.
- Следва: Director импортира EP009, генерира, слуша и одобрява 12-те гласа.

## EP009: „How One Website Visit Can Hack an iPhone“ (сцените са одобрени и са в production от 02.01.2027)
- Package `e97305cf-7028-4d11-9af6-350a5226eeaa`. 12-те гласа са одобрени от Director на 02.01.2027 (потвърдено в лога на production).
- 12-те сцени са в `remotion-engine/src/episodes/ep009/`: `Shot01`–`Shot12GeneratedScene.tsx`, `kit.ts` (рисуване), `Stage.tsx` (смени, надписи, вход от предишния SHOT), `timeline.ts` (думи към кадри), `narration.ts`. Посока: слоеве + жива карта.
- Проверено локално: реалната композиция `AT-FACTORY-REVISION-SHOT`, 11-те прехода след истинско кодиране (PSNR 39.2–43.5, 30 от 30 различни кадъра), `ep009-scenes.test.mjs`, общите тестове за сцени, `build:factory`, темпо 12–21 знака в секунда, около 20 кадъра в секунда на 4 ядра.
- Не е проверено: точните времена на истинските гласове (нямам достъп до тях) и звукът заедно с картината. Предварителният филм е с изчислено темпо и без звук.
- Локален преглед: `remotion-engine/concepts/ep009-film/` показва избрани кадри от всички SHOT-ове.
- Факти: сверени на 02.01.2027 по iVerify и Apple. Сверѝ пак преди публикуване.
- Кадрите и worker deploy са одобрени от Director на 02.01.2027. **Worker в production: `8f2d766d-d794-4eb3-9cd6-ff8c19fa9e6c` SUCCESS от `9fc0d9b4e56bef7d9c1135376f0390b8754888ea`**, 63 сцени, 12 от тях за EP009, worker-ът се е свързал с backend. Връщане назад: `7b798888f3d706acb00955e466885296f0069e2c`, заедно с `MEDIA_OS_REVIEWED_SCENE_SOURCE_SHA` на Worker. Backend не е пипан.
- Преди deploy: пусни и `node validate-factory-scenes.mjs`. Build-ът на worker-а отказва `document`, `window` и подобни в сцените; помощните canvas елементи се правят с React.
- **„Render all“ е изпълнен на 02.01.2027: 12/12 SHOT-а SUCCEEDED от първия път**, 12:22–13:19 UTC (57 мин), 18 143 кадъра (около 10:05), по логовете. Първо истинско изпълнение на редицата. Два пъти backend върна 409 на закъсняло съобщение за прогрес (SHOT06, SHOT09) след готов рендер; резултатът не е засегнат.
- Фактите са проверени отново на 02.01.2027 срещу iVerify и страниците на Apple за iOS 27.3 и 27.3.1: съвпадат, 27.3.1 е още последната версия. Статията на Report URI не е достъпна оттук. Отделният публичен пропуск hotd0g (иска вече инсталирано приложение) не е част от филма. Провери пак в деня на публикуване.
- **LOCK от Director за целия филм: 02.01.2027, 13:24:52 UTC.** Full Video е сглобен, проверката на кадрите и звука от MediaOS е PASS (18 143 кадъра).
- Пакет за публикуване: `docs/publishing/EP009_PUBLISHING_PACKAGE_AND_REVIEW_DRAFT_20270102.md`, с две версии на thumbnail, надписи, статии за Medium и DEV. **Чака одобрение от Director.** Нищо не е качено или насрочено.
- Отворено: SRT за новите епизоди (експортът смята начало 60/72 кадъра вместо 0/54 и бутоните са скрити). Нужна е поправка и отделно одобрен backend deploy.
- Следва: Director избира thumbnail и одобрява текстовете, после private качване. Фактите се проверяват пак в деня на публикуване.

Обновено: 2027-01-02

## „Render all“ (в production от 01.01.2027, по съгласие на Director)
- Предишен backend: `bf79b6ed-e35c-4e93-afa3-d1e61c30113b` SUCCESS от `5a7f709a88ca095ef6238ea8e3f3aaaaaf98cdc1` (схема V191). Idle проверка PASS, миграция V191 приложена, health UP, страницата съдържа „Render all“, API без вход връща 401. Worker `4253f09c` от `7b798888` не е пипан и се свързва. Връщане назад: `4d2db1ed9a8580e7856cc68c84ef71b6c515eda5`, заедно с двата SHA в pre-deploy командата.
- Един бутон за всички SHOT-ове и един общ LOCK. Обхват, одобрен от Director на 01.01.2027: разработка, после отделно съгласие за deploy. Описание: `docs/production/AT_RENDER_ALL_V1.md`.
- Нова миграция `V191`. Кодът на worker-а не е променян.
- Проверено локално: V1→V191 върху празен PostgreSQL 16 с обикновен потребител; старият път SHOT по SHOT остава цял; пълна репетиция в истинско приложение и браузър с 3 пробни SHOT-а: провал, продължение, корекция на SHOT01 с автоматично повторение само на SHOT02, общ LOCK, сглобен филм. Worker-ът в репетицията беше имитация с ffmpeg цветни кадри.
- Поправено по пътя: `StorageHealthService` разваляше транзакцията, когато потребителят на базата няма право да чете WAL.
- Връщане назад: версията от production (`4d2db1ed`) тръгва върху V191, проверено локално.
- Не е проверено: истински Remotion render през редицата и екранът след вход в production.
- Следва: първи опит със следващия епизод, с платено съгласие от Director в MediaOS.

## Календар за публикуване (в production от 01.01.2027, по съгласие на Director)
- Предишен backend: `d5df9890-fd74-41ab-8c37-82980241c03c` SUCCESS от `4d2db1ed9a8580e7856cc68c84ef71b6c515eda5` (схема V190). Idle проверка PASS, миграция V190 приложена, health UP, страницата съдържа календара, API без вход връща 401. Връщане назад: `de82e12365e0491cdc4ba38ada7d559860005d9a`, заедно с двата SHA в pre-deploy командата; проверено е, че тази версия тръгва върху V190.
- Първият опит (`c972c70d`, `f5b03638`) спря в build-а заради тест, който искаше superuser в базата. Production не беше засегнат.
- YouTube Shorts и DEV, одобрен обхват от Director на 01.01.2027. Описание и настройка: `docs/publishing/AT_PUBLISHING_CALENDAR_V1.md`.
- Нова миграция `V190`. Тя поправя и това, че Publishing, Reels, Distribution и Review не виждаха филма на EP00722.
- Проверено локално: V1→V190 върху празен PostgreSQL 16, тестове срещу фалшиви YouTube и DEV, пълен път за DEV в истинско приложение и браузър, 13 екрана с примерни данни. Качването на Short е проверено само в тестове.
- Не е проверено: истински YouTube, истински DEV, production данни.
- Следва: Director създава Google client и DEV ключ и ги въвежда в Railway. Дотогава календарът се вижда, но не може да публикува. Екраните след вход чакат преглед от Director.

## Нов изглед на MediaOS (в production от 01.01.2027, одобрен от Director)
- Предишен backend: `dcbe6d15-1047-4565-abae-be680c0ee959` SUCCESS от `de82e12365e0491cdc4ba38ada7d559860005d9a` (клон `claude/great-darwin-886ls0`, схема V189). Връщане назад: `fbad5251684a4225f12d4dad994fa1bb8fe0b773`, заедно с двата SHA в Backend pre-deploy командата. Worker не е пипан.
- Само frontend. Без промяна в Java, SQL, маршрути, LOCK или платени стъпки.
- Цветове в `frontend/src/styles/theme.css`, взети от одобрения thumbnail. Правило: лайм = следващата стъпка, виолетово = готово/LOCKED. Нов цвят с друго значение не се добавя.
- Начален екран (`EpisodeSelectorPage`, `home.css`): текущият епизод с кадър, напредък и един бутон „Continue with SHOTnn“.
- Екран на епизода: лента с SHOT-ове, широки според времетраенето, видео вляво, текст и глас вдясно. Докато няма глас, текстът и гласът са първи. `&view=full|publishing|reels|distribution|review` отваря направо раздела.
- Director чатът е скрит с `DIRECTOR_CHAT_VISIBLE=false` в `frontend/src/lib/directorChat.ts`. Кодът не е трит.
- Излишният обяснителен текст е махнат. Съгласието за платен глас и render остава.
- Прегледан в истински браузър с примерни данни (23 екрана, телефон и десктоп), не с данните от production. След deploy са проверени health, началната страница и файловете ѝ; екраните след вход чакат преглед от Director.

## Клонове
- Production от 31.12.2026: Backend `810bb9a2` от commit `8abe82e2be9db6c4dc18494de59540e421e5e920` и Worker `99eb1c72` от commit `a02e173ee1f2caf91f7e90ad4f30121df57d8848`, и двата SUCCESS, схема V189, 39 сцени в worker.
- Първият render на SHOT05 (31.12.2026, `d9e7dbda`) падна след озвучаването: новият worker image взе по-нов ffmpeg без опцията `-vsync`. Поправено с `-fps_mode:v passthrough`, а проверката на прехода с истински ffmpeg вече е в build-а на worker-а. Поправката е качена на Worker. Вторият render мина и Director съобщи LOCK. Следва SHOT01 V2, виж `EPISODES.md`.
- Rollback: Backend `56bd4948b087b9ee7e8e44401376127428e9225d` (V187), Worker `e9642d7b18798f18838c59abc2f83d06a171c4d2`. При връщане се сменят и SHA в Backend pre-deploy командата, и `MEDIA_OS_REVIEWED_SCENE_SOURCE_SHA` на Worker. V189 остава в базата, само добавя обекти.
- `MEDIAOS_CONTROL_GITHUB_BASE_COMMIT` и `..._SCENE_BASE_COMMIT` остават на старите SHA, затова AI редакцията на сцени в MediaOS (DeepSeek) е изключена fail-closed. Ръчният път не зависи от нея.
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
- Backend: 4 теста в `ControlAutonomousHttpTest`. Пускат се само при `CI_POSTGRES_URL` с `127.0.0.1` и падат и на `de82e123` (липсва `UniversalSceneVersionStore` в тестовия контекст).
- Тестове за Docker build-а: базата се казва `media_os`, а потребителят е обикновен, не superuser. Иначе локалната проверка пропуска или скрива грешки.
- Frontend vitest: 3 файла, които не се зареждат, защото са за `node --test` (`DirectorShotChat.history`, `universalSceneChatMode`, `PackageShotWorkspace.contract`). С `node --test` падат 4 теста в `DirectorShotChat.history` и 2 в `PackageShotWorkspace.contract`, всички за скрития чат.
- Remotion Node: 2 от 780 теста, във файловете `ep003-shot08-sharding-v3-p0`, `shot02-render-contract`.

## Блокирано
- Първият render на нова сцена чака deploy на V189 (виж „Преди deploy“).

## Следва
EP0072 SHOT05: Director избра D (галактика от 617 цифри) с искане да е по-разбираема. Сцената е готова в `src/episodes/ep0072/Shot05GeneratedScene.tsx` и е одобрена от Director на 31.12.2026 (това не е LOCK). Качена е в production. Следва платен render от Director. Проверена е през factory bundle с 918 кадъра и локално възстановен кадър от SHOT04, не с истинския LOCKED MP4 и без звук. Worker подава cue ID като `beat-N`. Моментите `reverse`, `open` и `search` в `shot05Timing.ts` са преценени като дял от beat и се сверяват на слух. SHOT04 е LOCKED и се пипа само с изрично искане за нова версия.

## 31.12.2026: EP00722 (нов монтаж на EP0072)
**Сега:** SHOT01–12 са LOCKED. Worker в production: worker `4253f09c-c8fc-4fe3-8fe9-872c252da192` SUCCESS от `7b798888f3d706acb00955e466885296f0069e2c`. Връщане назад: `e08611a721f5cd10e0f058f59cda2ae9e610fa08`, заедно с `MEDIA_OS_REVIEWED_SCENE_SOURCE_SHA`. Director отхвърли 0:00–0:30 от SHOT06. Новата първа част (боулинг + машината на крадеца, `shot06Lane.ts`) е в production. Предишен backend: `c55722eb-dd32-4ded-8d58-4bcd6ee94f73` SUCCESS от `fbad5251684a4225f12d4dad994fa1bb8fe0b773` (схема V189). Връщане назад: `2a82a4c2253ad9285b2b38b50eb5f842ad3a77a5`, заедно с двата SHA в Backend pre-deploy командата. Full Video е сглобен (14827 кадъра, 8:14). Director го прие. Чернова на пакета и изводите: `docs/publishing/EP00722_PUBLISHING_PACKAGE_AND_REVIEW_DRAFT_20270101.md`, thumbnail е одобрен (`docs/publishing/thumbnails/EP00722_thumbnail_APPROVED.webp`), заглавието също: „Why VISA Might Survive the Day RSA Breaks“. Описанието чака одобрение. Тегленето на Full Video прекъсваше след 30 секунди (async timeout на сървъра): поправено в кода (`spring.mvc.async.request-timeout: 60m` и ETag за продължаване) и е в production. Реалното теглене чака потвърждение от Director. Publishing, Reels, Distribution и Review четяха само `episode_director_film` и не виждаха филми от `episode_director_first_pass_film`: поправено с `V190`, в production. Редът `Full Video job … filmPresent=false` в лога е подвеждащ за нови епизоди: чете само старата таблица `episode_director_film`. При провал на сглобяването няма автоматичен втори опит за такива епизоди.

SHOT01 сцената е готова и тествана локално. Worker deploy `69e94424-bf8c-4b7d-b6e4-975308d9b1ab` SUCCESS от `ebd5dc2a4fb279bb840e7d8b1bc79d496853ba9e` (40 сцени, 85 теста). Връщане назад: `a02e173ee1f2caf91f7e90ad4f30121df57d8848`, заедно с `MEDIA_OS_REVIEWED_SCENE_SOURCE_SHA`. Backend не е променян. Director внесе епизода и одобри гласа на SHOT01. SHOT01 е рендериран и заключен по думите на Director на 31.12.2026. SHOT02: сцената е готова и тествана локално със синтетични cues, гласът е одобрен. Worker deploy `3d39683d-2ec9-4924-ac7d-8f99010b8f5a` SUCCESS от `ac3b98d60aead15e77dee52bbab8d930d574cc8d` (41 сцени, 85 теста). Връщане назад: `ebd5dc2a4fb279bb840e7d8b1bc79d496853ba9e` заедно с `MEDIA_OS_REVIEWED_SCENE_SOURCE_SHA`. SHOT02 е заключен по думите на Director. SHOT03: сцената е готова и тествана локално със синтетични cues, гласът е одобрен. Worker deploy `28036c10-7661-4667-8e23-a4dc5b652ad9` SUCCESS от `3e63586def4426abca04e221ba49437dd4011ea1` (42 сцени, 85 теста). Връщане назад: `ac3b98d60aead15e77dee52bbab8d930d574cc8d` заедно с `MEDIA_OS_REVIEWED_SCENE_SOURCE_SHA`. SHOT03 е заключен по думите на Director. Следва: избор на концепция за SHOT04.
