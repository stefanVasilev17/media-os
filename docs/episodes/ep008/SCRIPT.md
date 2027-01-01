# EP008: How One Website Visit Can Hack an iPhone

**Сценарият и заглавието са одобрени от Director на 01.01.2027.** Визуалните идеи под всеки SHOT са отхвърлени: идват нови, high-tech и анимирани. Гласът е на английски. 12 SHOT-а, 1498 думи, около 11:11 по темпото на EP00722. Точното време идва от гласа.

**Обещание към зрителя:** ще разбереш как една страница може да стигне до входовете ти, защо новата парола не стига и кое наистина те пази.

## SHOT01 · One tap, and nothing looks wrong

`0:00–0:47` · Отваряш обикновена страница. Нищо не изглежда нередно, а скрит код вече опитва.

> You open a website on your iPhone. The page loads. The video plays. Nothing looks wrong. But behind the page, hidden code is trying to copy the one thing that keeps you logged in. You did not download anything. You did not approve anything. You only opened a page. In the last days of December, researchers watched attackers build this tool on live websites, almost hour by hour. It is unfinished, and they have not seen it steal a real account. But it targets iPhones that are missing one update. So how does a web page reach through the glass? And would your phone stop it?

**Ново за зрителя:** Атаката започва само с отваряне на страница.

**Какво виждаме:** Нощен влак, истинска ръка с iPhone. Камерата минава през стъклото и зад спокойната страница се вижда втори, скрит процес.

**Източник:** IV

## SHOT02 · The wristband

`0:47–1:37` · Бисквитката за вход е като гривна от концерт: проверяват те веднъж, после гледат само гривната.

> First, what are they after? Not your password. Think of a concert. At the entrance, someone checks your ticket and your identity, once. Then you get a wristband. After that, nobody asks who you are. They only look at your wrist. Websites work the same way. You enter your password, and perhaps a code from your phone. Then the website gives your browser a small piece of data, called a session cookie. Your browser shows it with every request. That is why you are still logged in tomorrow. But notice what the wristband really proves. It does not prove who you are. It proves that somebody was checked at the door.

**Ново за зрителя:** Сайтът познава гривната, не теб.

**Какво виждаме:** Истински вход на концерт през нощта. Проверка, гривна, после само поглед към китката. Гривната се превръща в малкия запис, който браузърът показва.

**Източник:** GEN, IV

## SHOT03 · Why a new password may not save you

`1:37–2:27` · Копираната гривна отваря вратата без парола и без код. Новата парола не я анулира непременно.

> Now imagine someone copies your wristband. They put the copy in their own browser, on another continent. The website does not ask for a password. It does not send a code to your phone. It sees a valid wristband, and opens the door. So you change your password. That changes what is checked at the entrance. But the copy is already inside. That is why the researchers warn that a new password and two factor authentication do not stop a stolen session cookie. The cure is different. The website has to cancel every wristband it has given out, and check everyone again. Remember that. You will need it at the end.

**Ново за зрителя:** Aha 1: лекарството не е нова парола, а анулиране на старите входове.

**Какво виждаме:** Две еднакви гривни на две места. На входа сменят ключалката, а копието вече е вътре. Накрая всички гривни угасват наведнъж.

**Източник:** IV

## SHOT04 · Every page is a stranger

`2:27–3:18` · Safari държи всяка страница в затворена стая, а сайтовете не виждат бисквитките си един на друг.

> But a website cannot simply take your cookies. Safari is built on one assumption: every page is a stranger. So the code of a page runs inside a closed room, called a sandbox. It can draw, play video, and talk to servers. It cannot open your messages on its own. It cannot search through your files. And there is a second rule. One website is not allowed to read the cookies of another. The video page cannot ask for the cookie of your email. So two walls protect you. The room keeps the page away from the phone. And the browser keeps the websites away from each other. For ordinary code, both walls hold.

**Ново за зрителя:** Две стени пазят телефона в нормалния случай.

**Какво виждаме:** Разрез на телефона като истинска сграда: стая със стъклена стена, зад нея съобщения и файлове. Страницата опитва и двете врати и те остават затворени.

**Източник:** GEN, IV

## SHOT05 · One step past the edge

`3:18–4:18` · Двигателят на браузъра записва извън определеното място в паметта. Една грешна стойност и започва да вярва на нападателя.

> So how does anyone get out? Every page is handled by an engine called WebKit. Its job is to take code from strangers, and turn it into something you can see. To do that quickly, it keeps many small objects in memory, side by side, like boxes on a shelf. Every box has a size, and the engine must check that nothing is written past the edge. In December, Apple fixed a place where that check was not good enough. Code from a page could write beyond its own box, into the memory beside it. Engineers call this an out of bounds write. Change the right value next door, and the engine starts to trust something the attacker wrote. The page is no longer just being displayed. It is beginning to take control.

**Ново за зрителя:** Какво всъщност е „дупка“ в браузъра, обяснено с кутии на рафт.

**Какво виждаме:** Складов рафт с истински кутии и размери. Записът прелива с една клетка в съседната кутия и нейният етикет се сменя пред очите ни.

**Източник:** AP, IV, GEN

## SHOT06 · Underneath the rule

`4:18–5:10` · Инструментът не спори с правилото на браузъра. Опитва да мине под него, направо към файла с бисквитките.

> That is only the first wall. The attacker has a foothold inside Safari, but not in the rest of the phone. So the kit adds a second flaw. It tries to get the system to hand over files from outside the room. And now comes the part that matters most. Remember the rule: one website cannot read the cookies of another. The kit does not argue with that rule. It tries to go underneath it, straight to the file where Safari stores its cookies. Inside the browser, every website has its own locked drawer. Seen from below, they are all in the same cabinet. The rule was never broken. It was simply standing on a different floor.

**Ново за зрителя:** Aha 2: правилото е заобиколено отдолу, не е счупено.

**Какво виждаме:** Картотечен шкаф с отделни заключени чекмеджета. Камерата слиза под пода и вижда, че всички чекмеджета са в един и същ шкаф.

**Източник:** IV

## SHOT07 · Three out of twenty one

`5:10–6:07` · Успява 3 от 21 пъти. Звучи слабо, докато не си спомниш, че сайтът атакува всеки посетител.

> Does it work? Researchers at iVerify tested the kit on a virtual iPhone, running iOS twenty seven point zero point one. In twenty one attempts, it succeeded three times. What it read was a harmless system file. It did the same on a real iPhone seventeen Pro. The code also tries to take cookies, but the researchers have not seen the attackers succeed. Then, in their own lab, they changed the kit slightly. And it read the cookies. So the attackers are close. Three out of twenty one may sound like a weak attack. But a website does not attack one person, once. It tries with every visitor who has the right version. An attack like this does not have to be reliable. It only needs traffic.

**Ново за зрителя:** Ненадеждна атака пак е опасна, когато посетителите са много.

**Какво виждаме:** Тестова маса с телефон и 21 реални опита, които се редят един по един: 18 спират, 3 минават. После масата се превръща в поток от посетители.

**Източник:** IV

## SHOT08 · Fourteen hours

`6:07–6:54` · Поправката вече съществува от две седмици. След публикуването на кода нападателите са готови за около 14 часа.

> The strangest part is that the fix already existed. On December fourteenth, Apple released it, in iOS twenty seven point three. Three days later, the matching change in the WebKit code became public. On December twenty seventh, a researcher published a working exploit. And about fourteen hours after that, it was running on live websites. Not in a laboratory. On pages with real visitors. So this was never a race against an unknown flaw. The flaw was known, and the repair was ready. It was a race between two downloads. The attackers were downloading the exploit. And your phone still had to download the fix.

**Ново за зрителя:** Aha 3: надпревара между две изтегляния.

**Какво виждаме:** Една и съща нощ на два екрана: вляво кодът тръгва, вдясно телефон на нощно шкафче чака с неинсталиран ъпдейт. Реален часовник между тях.

**Източник:** IV, AP

## SHOT09 · The fix is also a map

`6:54–7:53` · Отвореният код се поправя с тест. Прочетен обратно, тестът показва къде е била дупката.

> Why would anyone make the repair public? Because WebKit is open source. Many people can study it, test it, and improve it. And when engineers repair a bug, they often add a test, to make sure it never comes back. That is good engineering. But read the test in the other direction, and it tells you what used to be broken. Researchers saw the attackers adapt several of these public tests, and run them on visitors' phones, inside a hidden frame. A test like that can answer one question. Has this phone been updated yet? The researchers saw no sign that these tests succeeded. But the lesson remains. Each security update has two readers. One uses it to close the door. The other uses it to find out where the door is.

**Ново за зрителя:** Всеки ъпдейт има двама читатели.

**Какво виждаме:** Инженерен чертеж на поправена врата. Инженерът чете чертежа и затваря; същият чертеж, обърнат, води друг към още непоправените врати.

**Източник:** IV, GEN

## SHOT10 · Tested on strangers

`7:53–8:42` · 449 промени за три дни, 40 за един час, изпробвани върху хора, които просто са отворили страница.

> And the attackers did not wait until it was finished. Researchers at Report URI kept capturing the kit, at first every five minutes. Over three days, they counted at least four hundred and forty nine changes. Forty of them came in a single hour. One version added cookie upload. Another repaired the attackers' own mistake. Then, for almost eleven hours, the hidden frame tried one bug after another, on people who had simply opened a page. Look at it from a distance, and it resembles any modern software team. Release. Measure. Correct. Release again. There is only one difference. These test users never agreed to be part of the test.

**Ново за зрителя:** Нападателите работят като софтуерен екип, но върху чужди телефони.

**Какво виждаме:** Работно бюро през нощта и жива лента с версии, която расте. Всяка нова версия стига до истински човек с телефон във влака от SHOT01.

**Източник:** IV

## SHOT11 · One supplier, many websites

`8:42–9:44` · Страницата зарежда чужди скриптове. Един пробит доставчик стига до сайтовете на 178 организации за ден.

> So far, the kit has been seen on a small number of websites. The bigger danger is delivery. A modern web page is rarely one program. It often loads scripts from other companies, for statistics, for advertising, for experiments. And such a script can act with the same trust as the page itself. In November, according to the researchers, attackers compromised one supplier like that. In a single day, visitors to the websites of one hundred and seventy eight organizations were exposed to older iPhone attack kits. In the same month, by their estimate, about one in three iPhones ran the versions that this new kit targets. Many have been updated since. But put those two facts together. One trusted supplier, and millions of phones. That is why the researchers raised the alarm before the attack was finished.

**Ново за зрителя:** Опасността не е в самия код, а в начина, по който стига до хората.

**Какво виждаме:** Познат новинарски сайт, разглобен на части, всяка от различен доставчик. Една част се сменя и промяната тръгва по всички сайтове, които я ползват.

**Източник:** IV, GEN

## SHOT12 · Close the door, cancel the wristbands

`9:44–11:11` · Какво наистина пази: версия 27.3.1 или по-нова, изход от всички устройства, по-малко чужди скриптове.

> So what really protects you? First, the update. The kit targets iOS twenty seven point zero through twenty seven point two point one. The main flaw is fixed in iOS twenty seven point three. The researchers recommend twenty seven point three point one, or later. Open Settings, General, Software Update, and look at the number yourself. Do not only wait for it to happen. Apple's software chief once said that automatic updates start rolling out one to four weeks after a release. Here, the attackers needed fourteen hours. Second, if you think you visited the wrong page, cancel the wristbands. In your important accounts, find the option to sign out of all devices. And if you build websites, remove every outside script you do not need.
>
> So, can a web page reach through the glass? On an old version, it can try, and sometimes it may succeed. On an updated phone, this door is closed. Your iPhone has strong walls. But walls age. A security update is not a new feature. It is the moment the wall is rebuilt. And on this wall, the last brick is a button that only you can press.

**Ново за зрителя:** Зрителят знае какво да направи още днес.

**Какво виждаме:** Същият влак, същата ръка. Отваря Settings, проверява номера и обновява. Вътре стената се затваря, старите гривни угасват. Камерата излиза обратно през стъклото.

**Източник:** IV, AP

## Карта на стойността

| Минута | Нова идея |
| --- | --- |
| 0:00 | Атаката започва само с отваряне на страница. |
| 0:47 | Сайтът познава гривната, не теб. |
| 1:37 | Aha 1: лекарството не е нова парола, а анулиране на старите входове. |
| 2:27 | Две стени пазят телефона в нормалния случай. |
| 3:18 | Какво всъщност е „дупка“ в браузъра, обяснено с кутии на рафт. |
| 4:18 | Aha 2: правилото е заобиколено отдолу, не е счупено. |
| 5:10 | Ненадеждна атака пак е опасна, когато посетителите са много. |
| 6:07 | Aha 3: надпревара между две изтегляния. |
| 6:54 | Всеки ъпдейт има двама читатели. |
| 7:53 | Нападателите работят като софтуерен екип, но върху чужди телефони. |
| 8:42 | Опасността не е в самия код, а в начина, по който стига до хората. |
| 9:44 | Зрителят знае какво да направи още днес. |

## Заглавие и thumbnail: три посоки

1. **How One Website Visit Can Hack an iPhone** (препоръчано). Thumbnail: палец докосва обикновен линк, от другата страна на стъклото друга ръка копира гривна. Текст: `JUST ONE TAP`
2. **Why a New Password Won't Save Your Account**. Thumbnail: сменена ключалка на входа, а копието вече е вътре. Текст: `ALREADY INSIDE`
3. **Hackers Needed 14 Hours. Your iPhone Needed an Update.** Thumbnail: два екрана и един часовник. Текст: `14 HOURS`

Заглавие 1 важи за телефон без поправката. Това се казва още в първата минута.

## Клипове, изрязани направо от филма

- SHOT03: Why a new password may not save you
- SHOT06: The attack that went underneath the rule
- SHOT09: The fix is also a map
- SHOT08: A race between two downloads

## Източници

- **IV**: iVerify + Report URI, 31.12.2026: https://www.iverify.com/blog/attackers-build-d0wnp0ur-ios-27-exploit-kit
- **AP**: Apple, iOS 27.3 (CVE-2026-132519): https://support.apple.com/en-us/150141 и iOS 27.3.1: https://support.apple.com/en-us/150281
- **LIMITS**: Няма потвърдени жертви. Часовата зона на часовете не е посочена в източника, затова казваме само около 14 часа. Кой стои зад атаката и имената на сайтовете не влизат във филма.
- **GEN**: Общо техническо знание за браузъри, сесии и памет. Без конкретни числа.
