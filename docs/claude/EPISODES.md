# Епизоди

Обновено 2026-12-31 по документи и код в Git. **Живата база не е проверена**, защото API изисква вход на Director. Преди работа по SHOT провери състоянието му в MediaOS.

| Епизод | SHOT-ове | Състояние |
| --- | --- | --- |
| EP001 | 12 | Завършен, защитен |
| EP002 | 11 | Мастер V4 LOCKED, защитен |
| EP003 | 11 | Завършен |
| EP004 | 15 | 15 от 15 LOCKED |
| EP005 | 12 | GTA. Завършен и качен в YouTube по думите на Director (02.01.2027). Код за всички 12, еталон за качество |
| EP006, EP007, EP0072 | – | **Премахнати от Director на 02.01.2027.** Виж долу |
| EP009 | 12 | iPhone и d0wnp0ur. Гласовете и кадрите са одобрени, „Render all“ мина 12/12 и **целият филм е LOCKED от Director на 02.01.2027**. Пакетът за публикуване чака одобрение |

## Премахнати епизоди: EP006, EP007, EP0072
По думите на Director на 02.01.2027: незавършените стари видеа не трябват.
- Няма ги в списъка с епизоди, в календара, в Control Center и в опашката за render. Сървърът отказва нов render, глас и LOCK за тях.
- Кодът на екраните и услугите им е изтрит. Последната версия с него е `3577c1e`.
- Сцените в `remotion-engine/src/episodes/ep006|ep007|ep0072` остават: EP00722 и build-ът на worker-а ползват части от тях.
- **MP4 и гласовете още не са изтрити.** Director се съгласи на 02.01.2027; изтрива ги сам от Settings, след като види списъка. Записите в базата остават.
- EP00722 е отделен, завършен епизод и не е засегнат.

## EP0072 (премахнат, пази се като източник за EP00722): дигитално доверие при картови плащания
Package `9dac04aa-6177-4a24-8f82-3b76d9242c68`. Източник: `docs/engineering/MEDIAOS_EX02_VERIFIED_PRODUCTION_INPUTS.md` (28.12.2026).

| SHOT | Тема | Глас | Видео |
| --- | --- | --- | --- |
| 01 | | да | LOCKED `f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4` |
| 02 | | да | LOCKED `2c67e4b3-45e2-4fc5-a479-a233ba4005ec` |
| 03 | | да | LOCKED `78328b4d-6d3f-48e9-8ea9-5dc4beb86500` |
| 04 | How your card proves it's real | да | LOCKED `0eb7a1b6-994c-47f7-93b3-3ab6d6dcbd10`, 1593 кадъра |
| 05 | A number anyone can see | да | LOCKED от Director на 31.12.2026, render ID не е проверен |
| 06 | One stolen key versus a broken algorithm | не | – |
| 07 | The price of keeping payments moving | не | – |
| 08 | A second proof goes to the bank | не | – |
| 09 | A healthy bank check is not a healthy network | не | – |
| 10 | A real RSA encryption dependency | не | – |
| 11 | Replacing trust across organizations | не | – |
| 12 | Crypto agility is the real defense, back to coffee | не | – |

### SHOT05: входни данни
- Одобрен Take `0a9333a1-f9d1-4a63-995f-2d9f9dbde098`, 28.8 s. Общо 918 кадъра с 54 начални.
- Текст: "Take two primes, seventeen and twenty three. Their product is three hundred and ninety one. Reversing this tiny example is easy. But a two thousand and forty eight bit RSA modulus has six hundred and seventeen decimal digits. This much larger number can be public. Finding its prime factors is intended to be extremely difficult. Recovering them would undermine the private key's protection."
- Cue кадри: 98 "seventeen and twenty three" · 199 "three hundred and ninety one" · 359 "a two thousand and forty eight bit RSA modulus" · 455 "six hundred and seventeen decimal digits" · 822 "Recovering them would undermine the private key's protection."
- Начален кадър: SHOT04, кадър 1592.
- Избрана концепция: D, „галактика“ от 617 цифри (31.12.2026). Опитът с DeepSeek graph е отхвърлен. `fixtures/ep0072-shot05-first-pass.json` е непрегледана чернова.

### SHOT01 V2 (31.12.2026)
Искане на Director: SHOT01–04 да грабват от началото, с Visa като hook. Старите LOCKED видеа и гласове се пазят.
- Одобрен текст: "Imagine the math that proves your Visa card is real just broke. You tap for coffee. The terminal still says: approved. That math is called RSA, and chip cards can use it to prove they are genuine. Visa-branded payments happen about nine hundred million times a day. If RSA falls, a public key could reveal the private key behind it. So, is your money still safe? The answer may surprise you. Let's follow your payment."
- Факти: 901 млн. средно на ден е за Visa-branded плащания, FY2025 (писмо на CEO). RSA се ползва за офлайн проверка на карти. Онлайн обработката на Visa е основно със симетрична криптография, затова не твърдим „цялата Visa работи с RSA“.
- Концепции: `remotion-engine/concepts/ep0072-shot01/` (A счупената карта, B гмуркане в чипа, C карта от точки и глобус). Director избра комбинация от трите. Развита е като непрекъсната 3D история в `v2/` (900 кадъра, без звук, приблизително време): счупена карта, чип, RSA с малки истински числа (n = 391 = 17 × 23, e = 3, d = 235, 42 → 342 → 42), глобус, частният ключ, въпрос, полет. Матова версия, чака одобрение. Новият глас се генерира след него.
- Матовият стил е одобрен от Director (31.12.2026). Production сцена: `remotion-engine/src/episodes/ep00722/Shot01GeneratedScene.tsx`. 13 cue-а (`shot01Timing.ts`) карат времето на историята. Проверена е през `AT-FACTORY-REVISION-SHOT` с примерни cue кадри, не с истински глас.
- Път без отключване на LOCK: `episode_key` е уникален, затова новият монтаж се внася като отделен епизод `EP00722` през съществуващия екран за импорт. EP0072 остава непокътнат. Не иска промяна в backend или миграция.
- **EP00722 SHOT01: LOCK по думите на Director на 31.12.2026** („Lock! Много добро!!!“). Render ID не е проверен. 
- **EP00722 SHOT02: LOCK по думите на Director на 31.12.2026** („Lock!“). Render ID не е проверен. 
- **EP00722 SHOT03: LOCK по думите на Director на 31.12.2026** („Lock!“). Render `5b7a6178-adf2-4381-8959-c62a445a43e1` по лога на worker-а. Следва SHOT04: концепции в `remotion-engine/concepts/ep00722-shot04/`. Director избра „паспорт + домино“ (концепции в `remotion-engine/concepts/ep00722-shot03/`). Картата застава пред граничната будка TERMINAL, списъкът с карти пада, паспортът се отваря; страниците CARD и BANK стават плочи до VISA; ключът, който терминалът вече знае, съвпада; подписите се проверяват отгоре надолу; RSA се разпада и плочите падат; край с REAL и FORGED, BOTH PASS. Файлове: `Shot03GeneratedScene.tsx`, `shot03Border.ts`, `shot03Timing.ts`. Гласът е одобрен от Director на 31.12.2026. Локален шев по пътя на worker-а: 43,7 dB.
- **EP00722 SHOT04: LOCK по думите на Director на 31.12.2026** („Lock!“). Render `ea86e838-59a1-4b18-90a7-678223ea194b` по лога на worker-а, 1406 кадъра. Гласът е одобрен от Director. Worker deploy `ebf01335-5f65-444e-81df-737b10278dc2` от `bdf4dc8ca2c59eff8f139e5e0775611bb339c81b`. Director избра „тенис мач + крепостта в чипа“. `Shot04GeneratedScene.tsx` сменя три свята: стена от копия (светът на SHOT03), арена (`shot04Arena.ts`) и крепост в чипа (`shot04Fortress.ts`). Числата са истинска учебна RSA (n=391, e=3, d=235) и се смятат в кода. Краен кадър: плочката PUBLIC 391, вход за SHOT05. Проверено локално: преход от SHOT03 41,5 dB, 30/30 различни кадъра, без черни и замръзнали кадри, с приблизителен глас.
- **EP00722 SHOT05: LOCK по думите на Director на 31.12.2026** („Lock!“). Render `8552e313-6c8b-449d-b731-53ae21d302af` по лога на worker-а, 878 кадъра. Гласът е готов по думите на Director. Worker deploy `c9c4f9d8-bb6a-434f-bb26-1d9877f75cea` от `12a376b0ee451de0e373a7ca5c91522adfb361d5`. Одобрената идея от EP0072 SHOT05 (17 × 23, 617 цифри, ключът) е направена наново в матовия 3D свят на EP00722, защото старата е плоска и неонова. `shot05Galaxy.ts` продължава арената на SHOT04: плочката 391 се разпада на 391 блокчета, които стават правоъгълник 17 × 23; 617 плочки с цифри се навиват в диск; после пазят PRIVATE KEY и падат. Краен кадър: откритият ключ с PRIVATE KEY AT RISK, вход за SHOT06. Проверено локално: преход от SHOT04 44,8 dB, 30/30 различни кадъра, без черни и замръзнали кадри, с приблизителен глас.
- **EP00722 SHOT06: LOCK по думите на Director** („Lock!“). Render `77091faf-25b3-40b3-92bc-3d829c91d5c2` по лога на worker-а, 1614 кадъра. Director отхвърли 0:00–0:30 на V1 и поиска коренна промяна. Полето с ключове отпада. Кафенето след 0:30 и гласът остават. Нови концепции A (градчето), B (боулинг), C (машината на крадеца) в `remotion-engine/concepts/ep00722-shot06-v2/`. Director избра „Комбинация“, без да каже коя; Claude взе B + C. V2 е в `shot06Lane.ts`: картите пазят ключове, машината разлага публичните номера и изстрелва топки. V2 е в production: worker `4bb56f72-0d4b-45b5-8fd0-0a257843f727` от `a1c4503fdb97b006d2a892519c61ac3f31c83369`. 
- **EP00722 SHOT07: LOCK по думите на Director** („Lock!“), по концепция D. Render `5404b9ae-c9cf-4a6a-9570-aee9a07108e9` по лога на worker-а, 906 кадъра. Гласът е одобрен по думите на Director. Worker `0b94af47-8cf0-48d2-a40c-1fc1257cbbac` от `fd7fab0558609ca4fd5cb171ccc0c61e6dd234c7`. Код: `Shot07GeneratedScene.tsx`, `shot07Shop.ts`, `shot07Timing.ts`. Първият (мостове, летище, планински магазин) е отхвърлен: „Много са детски“. Нови: A (операционна зала), B (терминал в разрез), C (релефна карта нощем) в `remotion-engine/concepts/ep00722-shot07-v2/`. Director поиска нещо доста по-разбираемо: добавена D (два магазина, една карта, разделен екран) в `remotion-engine/concepts/ep00722-shot07-v3/`. Гласът е готов по думите на Director. Worker deploy `115db91f-ff32-4119-8174-f5b1dc26aa6b` от `d86c5d051ec3155b7ad87335fb67695ab61aa905`. Director избра „общата основа + дървото на доверието“ (концепции в `remotion-engine/concepts/ep00722-shot06/`). Три свята: гмуркане в ключа от SHOT05, поле от 63 ключа върху основа RSA (`shot06Ground.ts`), кафенето от SHOT01 с дърво над терминала (`shot06Cafe.ts`, ползва `makeCafe`). Първият cue е първата дума, затова `shot06Timing.ts` няма отделна точка на кадър 54. Краен кадър: терминалът с NOT ENOUGH и TRUST FAILURE, вход за SHOT07. Проверено локално: преход от SHOT05 39,5 dB, 30/30 различни кадъра, без черни и замръзнали кадри, с приблизителен глас.
- **EP00722 SHOT08: LOCK по думите на Director** („Lock!“), по A + B с финал от C. Render `22e65e0c-03f9-4dd0-a02a-5e0816beedfc` по лога на worker-а, 1605 кадъра. Deploy по думите на Director. Worker `90360d9e-d477-4da3-8b0b-26b4b89521e3` от `d1f500ba4184ad4aa384d7ca3507accee5e74474`. Файлове: `Shot08GeneratedScene.tsx`, `shot08Wheels.ts`, `shot08Pay.ts`, `shot08Timing.ts`.
- **EP00722 SHOT09: LOCK по думите на Director** („Lock!“), по A + B. Render `36d03192-796d-43ce-ae06-8294989d9f22` по лога на worker-а, 822 кадъра. Гласът е одобрен по думите на Director. Worker `53060fb9-a22b-4301-b8ce-e2f9fbe07d62` от `e2b8645d8838ab4f66c4cae69472b445bc284592`. Файлове: `Shot09GeneratedScene.tsx`, `shot09Road.ts`, `shot09Call.ts`, `shot09Kit.ts`, `shot09Timing.ts`.
- **EP00722 SHOT10: LOCK по думите на Director** („Lock!“), по A + B + C. Render `01a511a5-996c-46c3-b139-a5e4ffcbb6cc` по лога на worker-а, 1722 кадъра. Гласът е одобрен по думите на Director. Worker `e929f1fa-6d2c-431c-a34e-e0839156833e` от `4ff82aab7965d2c22a4bbbdd3dcb0366e054927b`. Файлове: `Shot10GeneratedScene.tsx`, `shot10Laptops.ts`, `shot10House.ts`, `shot10Roles.ts`, `shot10Kit.ts`, `shot10Timing.ts`.
- **EP00722 SHOT11: LOCK по думите на Director** („Lock!“), по A + B. Render `b8e847ce-535b-4239-a0d9-abf901a656a0` по лога на worker-а, 904 кадъра. Director избра щепсела и контакта (първото изречение) и масата с устройствата (останалото). Файлове: `shot11Kit.ts`, `shot11Plug.ts`, `shot11Table.ts`, `shot11Timing.ts`, `Shot11GeneratedScene.tsx`. Локално: преход от SHOT10 37.9 dB и 30/30 различни кадъра, без черни или замръзнали кадри. Гласът е одобрен от Director. Worker deployment `e1b0f5d9-bd27-43f5-be36-d16ecf60266d` от `e08611a721f5cd10e0f058f59cda2ae9e610fa08`, 50 сцени. Връщане назад: `4ff82aab7965d2c22a4bbbdd3dcb0366e054927b` (SHOT10).
- **EP00722 SHOT12 (финал): LOCK по думите на Director** („Lock!“), по B + C + A. Render `f2d40eae-be7e-4fb3-a35b-dad91ca67344` по лога на worker-а, 1770 кадъра. Director избра комбинацията: машината със сменяемите части, двата магазина, обратно при кафето. Преди последното изречение се връщат две машини: едната не може да смени математиката си, другата може. Файлове: `shot12Kit.ts`, `shot12Machine.ts`, `shot12Shops.ts`, `shot12Cafe.ts`, `shot12Timing.ts`, `Shot12GeneratedScene.tsx`. Локално: преход от SHOT11 38.3 dB и 30/30 различни кадъра, без черни или замръзнали кадри. Гласът е одобрен от Director. Worker deployment `4253f09c-c8fc-4fe3-8fe9-872c252da192` от `7b798888f3d706acb00955e466885296f0069e2c`, 51 сцени. Връщане назад: `e08611a721f5cd10e0f058f59cda2ae9e610fa08` (SHOT11).
- **EP00722 Full Video: приет от Director („Супер е full video!“).** 12 SHOT-а, 14827 кадъра, 8:14, начало 16:02:44 и READY 16:06:43 UTC на 01.01.2027, един опит. Сглобява се без render от 12-те заключени MP4 с бутона „Approve final film assembly“ в раздел Full Video. Маршрутът `POST /film/assemble` липсваше в списъка на Director и бутонът щеше да бъде отказан. Поправен е и е в production: backend deployment `3023b6af-6e57-48ec-b2c6-66d4d9ef5cc9` от `2a82a4c2253ad9285b2b38b50eb5f842ad3a77a5`.
- SHOT02 подробности: Director избра комбинацията „картата кутия + полет през града“ (концепции в `remotion-engine/concepts/ep00722-shot02/`). Картата Visa се отваря, празна е и през нея се вижда градът; въпросът лети през PROVIDER и VISA до банката с парите; APPROVED се разцепва на REAL? и ALLOWED?; край в чипа. Файлове: `Shot02GeneratedScene.tsx`, `shot02City.ts`, `shot02Timing.ts`. Гласът е одобрен от Director на 31.12.2026, worker-ът е пуснат. Локален шев по пътя на worker-а: 40,6 dB.
- Пакет: `docs/episodes/ep00722/build_package.py` прави файла за импорт от изнесения EP0072 (SHA проверен). `EP00722_package.json` е готовият файл, минал през `EpisodePackageValidator`. Новите текстове за SHOT02–04 са одобрени от Director на 31.12.2026; SHOT05–12 са без промяна. След импорт `cueAnchor` фразите не се сменят. SHOT05 ще иска нов глас, render и LOCK.
