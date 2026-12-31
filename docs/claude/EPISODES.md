# Епизоди

Обновено 2026-12-31 по документи и код в Git. **Живата база не е проверена**, защото API изисква вход на Director. Преди работа по SHOT провери състоянието му в MediaOS.

| Епизод | SHOT-ове | Състояние |
| --- | --- | --- |
| EP001 | 12 | Завършен, защитен |
| EP002 | 11 | Мастер V4 LOCKED, защитен |
| EP003 | 11 | Завършен |
| EP004 | 15 | 15 от 15 LOCKED |
| EP005 | 12 | Има код за всички 12, еталон за качество |
| EP006 | 12 | Има код само за SHOT01 |
| EP007 | – | Има код за SHOT01–06. SHOT05 V2 LOCKED. За SHOT06 не е намерен LOCK |
| EP0072 | 12 | SHOT01–04 LOCKED, SHOT05: избрана D, сцената е готова за преглед |

## EP0072: дигитално доверие при картови плащания
Package `9dac04aa-6177-4a24-8f82-3b76d9242c68`. Източник: `docs/engineering/MEDIAOS_EX02_VERIFIED_PRODUCTION_INPUTS.md` (28.12.2026).

| SHOT | Тема | Глас | Видео |
| --- | --- | --- | --- |
| 01 | | да | LOCKED `f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4` |
| 02 | | да | LOCKED `2c67e4b3-45e2-4fc5-a479-a233ba4005ec` |
| 03 | | да | LOCKED `78328b4d-6d3f-48e9-8ea9-5dc4beb86500` |
| 04 | How your card proves it's real | да | LOCKED `0eb7a1b6-994c-47f7-93b3-3ab6d6dcbd10`, 1593 кадъра |
| 05 | A number anyone can see | да | **Отворен** |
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
