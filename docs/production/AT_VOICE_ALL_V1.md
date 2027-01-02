# Generate all voices V1

Един бутон генерира липсващите гласове на епизода по ред. Director дава едно съгласие за цената, чува ги един след друг и ги одобрява наведнъж. Одобрено от Director на 02.01.2027.

## Ред на работа
1. Director импортира пакета и отваря Full Video (или „Generate all voices at once“ от SHOT).
2. „I approve up to N characters“, „Generate all 12 voices“. Страницата може да се затвори.
3. Гласовете се слушат подред, с текста под плейъра. „Generate SHOT08 again“ иска ново съгласие само за този SHOT. При два Take се избира кой остава.
4. „I listened to all 12 voices“, „Approve all 12 voices“. След това се пишат сцените и идва „Render all“.

Claude не натиска бутона и не одобрява глас.

## Правила
- Стилът е Slow Natural, същият като в бутона за един SHOT. Знаците включват етикета за тон и паузите, затова са повече от текста (EP009: 10 127 срещу 8 274).
- Съгласието пази точните SHOT-ове, ревизии, SHA на текста и знаци. Базата не позволява второ плащане на същия SHOT със същото съгласие.
- Отказ от ElevenLabs (HTTP 4xx, например изчерпан лимит) е `REJECTED`: глас няма, редицата спира, ново съгласие продължава от същия SHOT.
- Неясен изход (прекъсната връзка, 5xx, рестарт по средата) е `UNCERTAIN`: този SHOT не се праща повече, защото може вече да е платен. Останалите продължават с ново съгласие. Отключването на такъв SHOT иска отделно решение на Director.
- „Stop“ не прекъсва глас, който вече се генерира.
- LOCKED SHOT-ове не участват. Докато „Render all“ работи, гласове не се сменят.
- Генериран глас не е одобрен глас. Render е възможен само след одобрението на Director.

## Какво се проверява автоматично
- Негодни за одобрение: фразите за анимациите не са намерени, файлът е повреден, няма звук.
- Само предупреждение: пауза над 4 секунди, край без затихване, темпо под 80 или над 185 думи в минута.
- Проверката **не** чува произношение и интонация. Времената на фразите идват от ElevenLabs, не от разпознаване на речта. Затова ги слуша Director.

## Код
- API: `GET` и `POST /api/v1/episode-packages/{packageId}/voice-all`, `POST …/stop`, `…/approve`.
- Java: `workflow/VoiceAllService`, `VoiceAllController`, `VoiceSoundCheck`. Платената заявка минава през `EpisodePackageVoiceStudioService.generateApproved`, общ път с бутона за един SHOT.
- SQL: `V192__voice_all.sql`. Таблици `voice_all_run`, `voice_all_shot`, `episode_package_voice_sound_check`.
- UI: `frontend/src/components/VoiceAllPanel.tsx`, `frontend/src/lib/voiceAll.ts`.
- ElevenLabs вече има граница от 5 минути за отговор. Звукът се превърта (byte ranges).
- Настройка: `MEDIAOS_VOICE_ALL_POLL_MS` (по подразбиране 5000). Нови ключове не са нужни.
- Тестове: `VoiceAllPostgresTest` (иска `CI_POSTGRES_URL` и ffmpeg), `VoiceSoundCheckTest`, `voiceAll.test.ts`.
