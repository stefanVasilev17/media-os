# EP00722: пакет за публикуване и преглед на изводите

**Статус: ЧЕРНОВА. Не е одобрена от Director и не е разрешение за публикуване.** 01.01.2027.
Full Video: Director го прие в чата („Супер е full video!“). Package `90ec7d6c-1c36-4576-973c-622ca62fd0b4`, 12 SHOT-а, 14827 кадъра, 30 fps, 8:14. SHA-256 на филма не е прочетен тук, пази се в MediaOS.

## 1. Заглавие (Director избира)
Искане на Director: гръмко, с RSA и VISA в началото. Издадените видеа на канала следват формата „Why …“.
1. **Why VISA Might Survive the Day RSA Breaks** (препоръка: форматът на канала, спори с въпроса от картинката)
2. If RSA Falls, Does VISA Fall With It?
3. VISA Without RSA: Is Your Money Still Safe?

## 2. Thumbnail (Director избира)
Първите три (`concepts/ep00722-thumbnail/`) са отхвърлени: твърде различни от издадените видеа. Нови три в стила на канала, 1280×720, `remotion-engine/concepts/ep00722-thumbnail-v2/`. VISA е обикновен текст, не официалното лого.
- **A. IF RSA BREAKS / IS VISA NEXT?** Поток от карти се влива в напукан катинар RSA (препоръка).
- **B. VISA WITHOUT RSA / STILL SAFE?** Горящ катинар RSA вляво, светеща карта VISA вдясно.
- **C. IF RSA BREAKS / STILL APPROVED?** Счупена карта VISA и терминал с APPROVED.

## 3. Description
```text
Imagine the math that proves your Visa card is real just broke. You tap for coffee, and the terminal still says: approved. Is your money safe?

In this Architectural Thinking episode we follow one coffee payment through a hypothetical break of RSA: from the chip in your card, through the terminal and the payment network, to your bank. Some layers fail. Others hold. The difference is architecture.

What you will learn:
- Why your money is not inside Visa, and what "approved" really means.
- How a terminal can trust a card it has never seen.
- Why one stolen key and a broken algorithm are different emergencies.
- Why the issuer's cryptogram is a second, independent proof.
- How strong AES can still be exposed when RSA protects its key.
- Why crypto agility is the real defense.

Who is this video for?
Software engineers, architects, security and payments engineers, and anyone curious about what happens behind a tap.

Chapters
00:00 The Math Behind Your Visa Card
00:33 Your Money Is Not Inside Visa
01:13 How a Terminal Trusts a Stranger
01:47 The Secret That Never Leaves the Chip
02:34 A Number Anyone Can See
03:03 One Stolen Key vs a Broken Algorithm
03:57 The Price of Keeping Payments Moving
04:27 The Second Proof Goes to the Bank
05:21 A Healthy Bank Check Is Not Enough
05:48 Strong AES, Exposed Key
06:46 Replacing Trust Across Organizations
07:16 Crypto Agility Is the Real Defense

Notes and sources
- The daily figure in the video is Visa's fiscal 2025 average of 901 million Visa-branded payments and cash transactions. Fiscal 2026 averaged 973 million.
- Visa Fiscal 2025 Annual Report: https://s29.q4cdn.com/385744025/files/doc_downloads/2025/Visa-Fiscal-2025-Annual-Report.pdf
- Visa Form 10-K, fiscal 2026: https://www.sec.gov/Archives/edgar/data/0001403161/000140316126000134/v-20260930.htm
- Visa Developer, Message Level Encryption: https://developer.visa.com/pages/encryption_guide
- EMVCo, EMV Chip Specifications (Book 2, Security and Key Management): https://www.emvco.com
- NIST, first finalized post-quantum standards (FIPS 203 ML-KEM, FIPS 204 ML-DSA): https://www.nist.gov/news-events/news/2024/08/nist-releases-first-3-finalized-post-quantum-encryption-standards
- NIST CSWP 39, Considerations for Achieving Crypto Agility: https://nvlpubs.nist.gov/nistpubs/CSWP/NIST.CSWP.39.pdf

The RSA break in this video is hypothetical. Architectural Thinking is an independent educational channel and is not affiliated with, sponsored by, or endorsed by Visa. Diagrams and animations are conceptual and do not represent Visa's internal infrastructure. Visa is a trademark of its owner.

#Cryptography #SystemDesign #Payments
```

## 4. Закачен коментар
```text
RSA is broken tomorrow morning. You run payments for a large retailer, and some of your shops have poor connectivity.
Do you:
A. Force every payment online and accept that some shops stop selling?
B. Keep offline approvals, but only for small amounts?
C. Suspend only the cards and terminals that depend on RSA?
What would you need to know before choosing? I'd love to hear from people who have run payment systems.
```

## 5. Reels (пряко изрязване, без нова разработка)
| Ред | Откъс | Кадри (край, изключително) | Дължина | Защо | Забележка |
| --- | --- | --- | --- | --- | --- |
| 1 | SHOT02 Your money is not inside Visa | 972–2171 | 0:40 | Изненада в първото изречение | Започва с „Here is the first surprise“ |
| 2 | SHOT01 The math behind your Visa card just broke | 0–972 | 0:32 | Най-силният hook | Свършва с „Let's follow your payment“, води към филма |
| 3 | SHOT08 A second proof goes to the bank | 8004–9609 | 0:54 | Отговорът: счупен RSA не значи достъп до парите | Започва с „Here is the second layer“ |
| 4 | SHOT04 The secret that never leaves the chip | 3200–4606 | 0:47 | Как чипът доказва тайна, без да я издаде | Първото изречение се връзва с SHOT03, да се прецени на слух |

## 6. Проверка на фактите
| Твърдение | Резултат |
| --- | --- |
| „about nine hundred million times a day“, брояч 901,000,000 | Вярно за фискална 2025. За фискална 2026 (355 млрд. годишно) Visa дава 973 милиона. Филмът не казва годината, затова бележката в описанието е задължителна. |
| RSA-2048 с OAEP и AES-GCM в ръководството на Visa | Потвърдено в документацията на Visa Developer (по резултати от търсене). |
| 617 цифри, 17 × 23 = 391 | Пресметнато, вярно. |
| ML-KEM за ключове, ML-DSA за подписи | Потвърдено от NIST. |
| Подпис на чипа с RSA и непредвидимо число | Потвърдено от вторични източници. EMV Book 2 не е отворен. ECC също вече е позволен, филмът казва „can use“, което е точно. |

## 7. Състояние на проверките
| Gate | Състояние |
| --- | --- |
| Картина и ред на SHOT-овете | PASS: 12 LOCK-а, MediaOS провери MP4, Director прие филма |
| Звук (ниво, пикове, преходи) | PENDING: MP4 не е измерван |
| Английски SRT | PENDING: трябва реалното време на думите |
| Заглавие, thumbnail, описание | PENDING: избор и одобрение от Director |
| Права за името и знака Visa | PENDING |
| Reels | PENDING |
| Private upload и публикуване | PENDING: само с изрично съгласие |

**Пречка в MediaOS:** Publishing, Reels, Distribution и Review търсят филма само в `episode_director_film`. Филмите на новите епизоди са в `episode_director_first_pass_film`, затова тези раздели няма да видят този филм. Бутоните за transcript и subtitles също са скрити за такива епизоди. Нужна е поправка в кода и отделно одобрен deploy.

## 8. Изводи (предложение, не са постоянни правила)
Какво проработи:
- Един разказ и една позната сцена (кафето) от начало до край.
- Предметите показват какво прави алгоритъмът. Абстрактните ключове „не говореха нищо“.
- Матовият 3D свят вместо плоски карти.
- Комбинация от концепции често беше по-силна от една избрана.

Какво да подобрим:
- SHOT06 (0:00–0:30) и SHOT07 минаха през нова визуализация. Следващия път концепциите да се проверяват за „детско“ и за яснота, преди да ги покажа.
- Числа, които стареят, да носят година на екрана.
- Пълният път до Full Video и публикуване да се провери преди първия SHOT, а не след последния.
