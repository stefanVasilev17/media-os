# EP009: пакет за публикуване и преглед на изводите

**Статус: ЧЕРНОВА за одобрение от Director. Не е разрешение за публикуване.** 02.01.2027.
Филм: LOCK от Director за 12 SHOT-а в 13:24:52 UTC („Render all LOCKED by the Director“ в лога). Package `e97305cf-7028-4d11-9af6-350a5226eeaa`, 18 143 кадъра, 30 fps, 10:04,8. Сглобяване: `FULL_VIDEO_SOURCE_SEQUENCE_QA_PASS frames=18143 pixelHashesMatch=true audioDecoded=true` в 13:30:54 UTC. SHA-256 не е прочетен тук, пази се в MediaOS.

## 1. Заглавие (одобрено от Director)
**How One Website Visit Can Hack an iPhone**

## 2. Thumbnail (чака избор)
По схемата на одобрения еталон EP00722: счупеното вляво, защитеното вдясно.
- **A (препоръчан):** `docs/publishing/thumbnails/EP009_thumbnail_A.jpg`. Страницата праща лъч през стъклото на телефон с iOS 27.2.1; вдясно телефон с iOS 27.3.1 в щит. Показва точно обещанието на заглавието.
- **B:** `docs/publishing/thumbnails/EP009_thumbnail_B.jpg`. От същия телефон излиза картата „Logged in“. Показва какво се краде.

1920×1080, под 2 MB, четат се при 320 px. Версиите на екраните са верни по iVerify и Apple. Телефонът е общ модел без логото на Apple. Източник: `remotion-engine/concepts/ep009-thumbnail/`. Шрифт Open Sans (OFL).

## 3. Description
```text
You open a website on your iPhone. Nothing looks wrong. Behind the page, hidden code is trying to copy the one thing that keeps you logged in.

In late December 2026, researchers watched attackers build an iPhone exploit kit on live websites, almost hour by hour. This episode follows the attack layer by layer: from the web page, through Safari and the sandbox, to the file where your sessions are stored. Then it shows what closes the door.

Check your version now: Settings > General > Software Update. The kit targets iOS 27.0 through 27.2.1. The main flaw is fixed in iOS 27.3. The researchers recommend 27.3.1 or later.

What you will learn:
- Why a stolen session cookie can matter more than a stolen password.
- Why changing your password may not remove someone who is already inside.
- How a browser sandbox works, and what "out of bounds write" means.
- How an attack can go underneath a security rule without breaking it.
- Why a public fix also helps attackers, and why that makes updates urgent.
- What website owners should do about third-party scripts.

Who is this video for?
iPhone owners, software engineers, architects, security engineers and anyone who builds websites.

Chapters
00:00 One Tap, and Nothing Looks Wrong
00:43 The Wristband That Keeps You Logged In
01:31 Why a New Password May Not Save You
02:18 Every Page Is a Stranger
03:02 One Step Past the Edge
03:53 Underneath the Rule
04:35 Three Out of Twenty-One
05:25 The Fourteen-Hour Race
06:09 The Fix Is Also a Map
07:03 Tested on Strangers
07:52 One Supplier, Many Websites
08:46 Close the Door, Cancel the Wristbands

Notes and sources
- The researchers have not seen this kit steal cookies, messages or passwords from a real device. They read Safari cookies in their own lab with a slightly modified version.
- "About one in three iPhones" is the researchers' estimate for November 2026, before iOS 27.3. Fewer phones are exposed today.
- iVerify and Report URI, December 31, 2026: https://www.iverify.com/blog/attackers-build-d0wnp0ur-ios-27-exploit-kit
- Apple, security content of iOS 27.3 (CVE-2026-132519): https://support.apple.com/en-us/150141
- Apple, security content of iOS 27.3.1: https://support.apple.com/en-us/150281
Facts checked on January 2, 2027. This story is still developing.

Architectural Thinking is an independent educational channel and is not affiliated with, sponsored by, or endorsed by Apple, iVerify or Report URI. Animations are conceptual and contain no exploit instructions. iPhone, iOS and Safari are trademarks of Apple Inc.

#iPhone #CyberSecurity #SystemDesign
```

## 4. Закачен коментар
```text
Quick check: which iOS version is your phone running right now? Settings > General > Software Update.

And one for the engineers. A critical fix is public, and so is a working exploit. Do you:
A. Push the update to everyone at once and accept the risk of a bad release?
B. Roll it out gradually and accept that some users stay exposed for days?
C. Roll out gradually, but block old versions from sensitive actions until they update?
What would you choose, and what would change your mind?
```

## 5. Tags (YouTube, до 500 знака)
```text
iphone hacked, iphone security, ios 27, ios 27.3.1, safari exploit, webkit, d0wnp0ur, session cookie, session hijacking, cookie theft, browser sandbox, out of bounds write, exploit kit, ios update, software update, cybersecurity, web security, third party scripts, system design, software architecture, architectural thinking
```

## 6. Настройки при качване
Science & Technology, английски, не е за деца, стандартен лиценз, глави от описанието, playlist за сигурност и архитектура. Първо като **Private** за проверка на главите, надписите и звука.
**Altered content:** гласът е AI клонинг на собствения ти глас. Отговорът на въпроса в YouTube Studio е твой, по текста, който виждаш там.

**Надписи:** `docs/publishing/EP009_captions_EN_for_YouTube.txt`, 183 надписа, най-много 42 знака на ред. YouTube Studio → Subtitles → English → Add → Auto-sync → постави текста. Текстът съвпада с одобрения сценарий дума по дума.

## 7. Shorts и Reels (пряко изрязване от филма)
Раздел Reels → отрязък по избор → „Start“ и „End“ в секунди. Началото е половин секунда преди гласа.

| Ред | Заглавие | SHOT | Start | End | Дължина | Защо |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | The fix existed. The attackers won the race | 08 | 325.800 | 368.167 | 0:42 | Започва с изненада и завършва с извод |
| 2 | One website. One tap. Your login | 01 | 0 | 42.400 | 0:42 | Най-силният hook, води към филма |
| 3 | They don't want your password | 02 | 43.700 | 90.467 | 0:47 | Гривната от концерта, ясна сама по себе си |
| 4 | Every security update has two readers | 09 | 369.467 | 422.933 | 0:53 | За инженери |
| 5 | Why a new password may not save you | 02 + 03 | 43.700 | 137.800 | 1:34 | Пълната история. SHOT03 сам не е разбираем без гривната |

Описание за всеки: `Full story: How One Website Visit Can Hack an iPhone. Update to iOS 27.3.1 or later. #iPhone #CyberSecurity #Shorts`
Клип 1 и 4 са и двата за поправката, затова да излязат през няколко дни.

## 8. Статии
| Платформа | Файл | Тема | Какво остава |
| --- | --- | --- | --- |
| Medium | `EP009_medium_article_EN.md` (около 1500 думи) | The Fix Was Ready for Two Weeks. The Attackers Needed Fourteen Hours. | Две места `[AUTHOR]` за истински твой опит, собствена редакция, линк към видеото, обявяване на AI помощ по правилата на Medium |
| DEV | `EP009_dev_article_EN.md` (около 1250 думи) | Changing the Password Does Not End the Session | Твоя редакция. Без линк към канала. Кодът е изпълнен с PostgreSQL 16, тестът минава |

LinkedIn:
```text
A password reset does not remove an attacker who already has your session cookie.

The password is checked once, at the door. After that, the browser only shows its wristband. Copy the wristband, and the door no longer matters.

Researchers at iVerify and Report URI watched attackers build an iPhone exploit kit that goes after exactly that file. The fix had been available for two weeks. The exploit reached live websites about fourteen hours after it was published.

Two questions for your next design review:
1. Can a user end every session with one button, effective immediately?
2. Do you measure when the fix shipped, or when your users actually had it?

I animated the whole story, layer by layer. Link in the first comment.
```

## 9. Ред на публикуване (предложение)
1. Днес или утре: одобрение на thumbnail и описание, private качване, проверка.
2. Видеото възможно най-скоро. Темата е актуална от 31.12.2026 и бързо остарява.
3. Същия ден: LinkedIn и клип 2. След 1 ден: клип 1 и Medium. След 2–3 дни: клип 3 и DEV. После клип 4 и 5.

Не съм насрочвал нищо. Календарът в MediaOS още чака ключовете за YouTube и DEV. Дотогава всичко се качва ръчно.

## 10. Проверка на фактите, 02.01.2027
| Твърдение във филма | Резултат |
| --- | --- |
| 3 от 21 опита, виртуален iPhone, iOS 27.0.1, безобиден системен файл; и iPhone 17 Pro | Потвърдено, iVerify |
| Поправка на 14.12, промяна в WebKit на 17.12, публичен exploit на 27.12, около 14 часа до сайтовете | Потвърдено, iVerify (21:03 → 11:17) и Apple |
| Най-малко 449 промени, 40 за един час, почти 11 часа тестове | Потвърдено, iVerify |
| 178 организации за един ден през ноември | Потвърдено, iVerify |
| Около един на три iPhone | Оценка на iVerify (35,7% за 27.0 и 27.2). В описанието има бележка |
| Out of bounds write, CVE-2026-132519 | Потвърдено, Apple |
| Целеви версии 27.0–27.2.1, препоръка 27.3.1 | Потвърдено; 27.3.1 е последната версия днес |
| Автоматични обновления след 1–4 седмици | iVerify цитира изказване от 2022 |

Статията на Report URI не беше отворена (мрежата не я допуска). **Да се провери пак в деня на публикуване:** има ли по-нова iOS и потвърдени жертви.

## 11. Състояние на проверките
| Gate | Състояние |
| --- | --- |
| Картина, ред, сглобяване | PASS: LOCK от Director и проверка на MediaOS |
| Звук: ниво, пикове, преходи | PENDING: MP4 не е измерван. Да се изслуша целият филм в private качването |
| Факти | PASS на 02.01.2027; повторна проверка при публикуване |
| Заглавие | PASS |
| Thumbnail | PENDING: избор от Director |
| Описание, коментар, tags | PENDING: одобрение |
| Глави | Пресметнати от реалните кадри; PENDING проверка в private качване |
| Надписи | Текстът е PASS; времената ги слага YouTube |
| Имена и марки | iPhone се споменава описателно, без лого. Окончателната преценка е на Director |
| Shorts | PENDING: изрязване и преглед |
| Публикуване | PENDING: само с изрично съгласие |

**Известна пречка:** бутоните за SRT и transcript в MediaOS са скрити за новите епизоди. Експортът (`exportSources`) смята начало на гласа 60/72 кадъра, а тук е 0/54, затова не бива просто да се показват. Нужна е малка поправка и отделно одобрен deploy. Auto-sync в YouTube върши работа дотогава.

## 12. Изводи (предложение, не са постоянни правила)
Какво проработи:
- „Render all“: 12 от 12 SHOT-а от първия път за 57 минути, без междинни разговори. Преглед на целия филм преди плащане вместо 12 отделни прегледа.
- Един свят с ясни роли (карта, телефон, слоеве) и едно сравнение (гривната), което се връща на финала.
- Актуална тема, проверена по първичните източници, и ясно казано какво НЕ е доказано.

Какво да подобрим:
- Проверките от worker build-а да се пускат локално още докато се пишат сцените. Сега едната спря файла точно преди deploy.
- Всеки планиран Short да се проверява дали се разбира сам още в сценария. SHOT03 разчита на SHOT02.
- Истинските субтитри (SRT) да работят и за новите епизоди преди EP010.
- Звукът да се мери автоматично след сглобяването.
