# Publishing Calendar V1

Съгласие на Director, 01.01.2027: MediaOS сам публикува **само** това, което Director е одобрил с „Approve & schedule“, в избрания от него час. Обхват: YouTube Shorts и статии в DEV. Всичко друго остава ръчно.

## Как работи
- Екран `#/calendar`. Готовите Shorts (LOCKED вертикална версия) и DEV статии се отварят с точния текст, който ще излезе.
- „Approve & schedule“ записва копие на текста. Ако източникът се промени след това, публикацията спира и нищо не излиза.
- Short: качва се един час по-рано като private с `publishAt`. YouTube сам го отваря в часа, после MediaOS проверява, че е public.
- DEV: изпраща се в самия час. Линкът се записва и в Distribution.
- Неясен отговор: състояние `CHECK`. MediaOS не изпраща втори път, докато Director не каже дали публикацията е излязла.
- Закъснение над 3 часа: нищо не излиза, избира се нов час.
- „Pause publishing“ спира новите изпращания. Shorts, които вече са в YouTube, се отварят в часа си.

## Код
`backend/.../publishing/`: `PublishingCalendarService` (действия на Director), `PublishingRunner` (изпращане, собствена нишка, едно по едно), `YouTubeClient`, `DevClient`, `PublishingCrypto`. Схема: `V190__publishing_calendar.sql`, която добавя и изгледа `episode_current_film`. Чрез него Publishing, Reels, Distribution и Review виждат новите филми (EP00722).

## Еднократна настройка
Стойностите се въвеждат само като променливи на backend услугата в Railway, никога в чат или Git.

| Променлива | Откъде |
| --- | --- |
| `MEDIAOS_PUBLISHING_KEY` | 32 случайни байта в base64. Шифрова достъпа до YouTube. |
| `YOUTUBE_CLIENT_ID`, `YOUTUBE_CLIENT_SECRET` | Google Cloud: включен YouTube Data API v3, OAuth client тип „Web application“ |
| `DEV_TO_API_KEY` | DEV: Settings → Extensions → API Keys |

- Redirect URI в Google: `https://media-os-backend-production.up.railway.app/api/v1/publishing/youtube/callback`
- Адресът идва от `MEDIA_OS_PUBLIC_URL`, а без нея от `RAILWAY_PUBLIC_DOMAIN`. Трябва да съвпада с redirect URI.
- OAuth приложението трябва да е „In production“. В „Testing“ достъпът изтича след 7 дни.
- След това Director натиска „Connect YouTube“ в календара.

## Още непроверено
Реален отговор от YouTube и DEV. Правилата на платформите са от търсене, защото официалните страници не се отварят от облачната среда. Първата реална проверка е с една публикация, избрана от Director.
