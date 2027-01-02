#!/usr/bin/env python3
"""EP009 single source: writes SCRIPT.md for reading. The import file is written only with --approved, after the Director's approval."""
import json, pathlib, re, sys

HERE = pathlib.Path(__file__).parent
TITLE = "How One Website Visit Can Hack an iPhone"
WPM = 134  # measured on the finished EP00722 (1105 words, 8:14)
VOICE = ("Existing creator clone in ElevenLabs, subject to verified profile and spend authorization. Calm senior architect, natural documentary "
         "authority, story-first delivery, natural pauses. Slow Natural Take; no artificial speed-up. Say iOS as letters. ")

# key, title, Bulgarian summary, new insight, narration, visual idea, camera, voice note, beats(anchor, direction), sources
S = [
("One tap, and nothing looks wrong",
 "Отваряш обикновена страница. Нищо не изглежда нередно, а скрит код вече опитва.",
 "Атаката започва само с отваряне на страница.",
 "You open a website on your iPhone. The page loads. The video plays. Nothing looks wrong. But behind the page, hidden code is trying to copy the one thing that keeps you logged in. You did not download anything. You did not approve anything. You only opened a page. In the last days of December, researchers watched attackers build this tool on live websites, almost hour by hour. It is unfinished, and they have not seen it steal a real account. But it targets iPhones that are missing one update. So how does a web page reach through the glass? And would your phone stop it?",
 "Нощен влак, истинска ръка с iPhone. Камерата минава през стъклото и зад спокойната страница се вижда втори, скрит процес.",
 "Close on the phone, then one continuous move through the glass.", "Quiet and concrete. Hold after: you only opened a page.",
 [("You open a website", "A thumb taps an ordinary link on a phone in a night train."), ("Nothing looks wrong", "The page plays a video; its surface stays completely normal."), ("hidden code", "The camera passes through the glass: a second process works behind the page."), ("You only opened a page", "Back at the surface: the single tap is the only action taken."), ("almost hour by hour", "The same page is captured again and again and its code keeps changing."), ("missing one update", "Two identical phones; only the version number differs."), ("reach through the glass", "The hidden process touches the inside of the glass.")],
 ["IV"]),
("The wristband",
 "Бисквитката за вход е като гривна от концерт: проверяват те веднъж, после гледат само гривната.",
 "Сайтът познава гривната, не теб.",
 "First, what are they after? Not your password. Think of a concert. At the entrance, someone checks your ticket and your identity, once. Then you get a wristband. After that, nobody asks who you are. They only look at your wrist. Websites work the same way. You enter your password, and perhaps a code from your phone. Then the website gives your browser a small piece of data, called a session cookie. Your browser shows it with every request. That is why you are still logged in tomorrow. But notice what the wristband really proves. It does not prove who you are. It proves that somebody was checked at the door.",
 "Истински вход на концерт през нощта. Проверка, гривна, после само поглед към китката. Гривната се превръща в малкия запис, който браузърът показва.",
 "Follow the wrist from the entrance into the crowd, then match cut to the browser request.", "Warm, everyday tone.",
 [("Not your password", "A password field stays closed and untouched."), ("Think of a concert", "A real venue entrance at night."), ("checks your ticket", "Identity and ticket are checked once."), ("you get a wristband", "The band closes around the wrist."), ("only look at your wrist", "The next door opens after one glance at the band."), ("a code from your phone", "Password and code pass the website check."), ("session cookie", "The website hands the browser one small record."), ("with every request", "The same record travels with each request."), ("somebody was checked at the door", "The band is shown without a face behind it.")],
 ["GEN", "IV"]),
("Why a new password may not save you",
 "Копираната гривна отваря вратата без парола и без код. Новата парола не я анулира непременно.",
 "Aha 1: лекарството не е нова парола, а анулиране на старите входове.",
 "Now imagine someone copies your wristband. They put the copy in their own browser, on another continent. The website does not ask for a password. It does not send a code to your phone. It sees a valid wristband, and opens the door. So you change your password. That changes what is checked at the entrance. But the copy is already inside. That is why the researchers warn that a new password and two factor authentication do not stop a stolen session cookie. The cure is different. The website has to cancel every wristband it has given out, and check everyone again. Remember that. You will need it at the end.",
 "Две еднакви гривни на две места. На входа сменят ключалката, а копието вече е вътре. Накрая всички гривни угасват наведнъж.",
 "One side by side view of the same account, then a slow rise above the venue.", "Pause before: the copy is already inside.",
 [("copies your wristband", "An exact second band appears."), ("on another continent", "The copy is used far away, on another screen."), ("opens the door", "The door opens with no password and no code."), ("you change your password", "The lock at the entrance is replaced."), ("the copy is already inside", "The copied band walks on, unaffected."), ("two factor authentication", "The second check also stands only at the entrance."), ("cancel every wristband", "All bands go dark at once; everyone returns to the entrance.")],
 ["IV"]),
("Every page is a stranger",
 "Safari държи всяка страница в затворена стая, а сайтовете не виждат бисквитките си един на друг.",
 "Две стени пазят телефона в нормалния случай.",
 "But a website cannot simply take your cookies. Safari is built on one assumption: every page is a stranger. So the code of a page runs inside a closed room, called a sandbox. It can draw, play video, and talk to servers. It cannot open your messages on its own. It cannot search through your files. And there is a second rule. One website is not allowed to read the cookies of another. The video page cannot ask for the cookie of your email. So two walls protect you. The room keeps the page away from the phone. And the browser keeps the websites away from each other. For ordinary code, both walls hold.",
 "Разрез на телефона като истинска сграда: стая със стъклена стена, зад нея съобщения и файлове. Страницата опитва и двете врати и те остават затворени.",
 "Cutaway of the phone; the camera stays on one stable orientation.", "Precise, reassuring.",
 [("every page is a stranger", "A page arrives and is taken to a separate room."), ("called a sandbox", "The room closes; its limits become visible."), ("play video", "Allowed actions run inside the room."), ("open your messages", "The request toward messages stops at the wall."), ("a second rule", "Separate compartments appear, one per website."), ("the cookie of your email", "The video page asks for the email cookie and is refused."), ("two walls protect you", "Both walls are seen in one frame."), ("both walls hold", "Every ordinary request ends at a closed door.")],
 ["GEN", "IV"]),
("One step past the edge",
 "Двигателят на браузъра записва извън определеното място в паметта. Една грешна стойност и започва да вярва на нападателя.",
 "Какво всъщност е „дупка“ в браузъра, обяснено с кутии на рафт.",
 "So how does anyone get out? Every page is handled by an engine called WebKit. Its job is to take code from strangers, and turn it into something you can see. To do that quickly, it keeps many small objects in memory, side by side, like boxes on a shelf. Every box has a size, and the engine must check that nothing is written past the edge. In December, Apple fixed a place where that check was not good enough. Code from a page could write beyond its own box, into the memory beside it. Engineers call this an out of bounds write. Change the right value next door, and the engine starts to trust something the attacker wrote. The page is no longer just being displayed. It is beginning to take control.",
 "Складов рафт с истински кутии и размери. Записът прелива с една клетка в съседната кутия и нейният етикет се сменя пред очите ни.",
 "Slow push along the shelf to the single edge that fails.", "Slow down at: beyond its own box.",
 [("an engine called WebKit", "Page code enters the engine; a picture comes out."), ("boxes on a shelf", "Objects stand side by side with visible sizes."), ("past the edge", "A check stops a write exactly at the edge."), ("was not good enough", "One check lets a value through."), ("beyond its own box", "The write crosses into the next box."), ("out of bounds write", "The crossed edge is marked; the term appears once."), ("starts to trust", "The neighbour's label changes and the engine reads it as its own."), ("beginning to take control", "The engine follows the changed value.")],
 ["AP", "IV", "GEN"]),
("Underneath the rule",
 "Инструментът не спори с правилото на браузъра. Опитва да мине под него, направо към файла с бисквитките.",
 "Aha 2: правилото е заобиколено отдолу, не е счупено.",
 "That is only the first wall. The attacker has a foothold inside Safari, but not in the rest of the phone. So the kit adds a second flaw. It tries to get the system to hand over files from outside the room. And now comes the part that matters most. Remember the rule: one website cannot read the cookies of another. The kit does not argue with that rule. It tries to go underneath it, straight to the file where Safari stores its cookies. Inside the browser, every website has its own locked drawer. Seen from below, they are all in the same cabinet. The rule was never broken. It was simply standing on a different floor.",
 "Картотечен шкаф с отделни заключени чекмеджета. Камерата слиза под пода и вижда, че всички чекмеджета са в един и същ шкаф.",
 "One vertical move: from the locked drawers down through the floor.", "Let the last sentence land.",
 [("only the first wall", "The first wall has a gap; the second still stands."), ("adds a second flaw", "A second, separate weakness is added to the chain."), ("files from outside the room", "The request goes around the room toward stored files."), ("does not argue with that rule", "The locked drawers remain closed."), ("go underneath it", "The camera drops below the floor."), ("straight to the file", "One single file holds the cookies."), ("its own locked drawer", "From above: separate drawers."), ("in the same cabinet", "From below: one cabinet."), ("on a different floor", "Rule and attack path are seen on two levels.")],
 ["IV"]),
("Three out of twenty one",
 "Успява 3 от 21 пъти. Звучи слабо, докато не си спомниш, че сайтът атакува всеки посетител.",
 "Ненадеждна атака пак е опасна, когато посетителите са много.",
 "Does it work? Researchers at iVerify tested the kit on a virtual iPhone, running iOS twenty seven point zero point one. In twenty one attempts, it succeeded three times. What it read was a harmless system file. It did the same on a real iPhone seventeen Pro. The code also tries to take cookies, but the researchers have not seen the attackers succeed. Then, in their own lab, they changed the kit slightly. And it read the cookies. So the attackers are close. Three out of twenty one may sound like a weak attack. But a website does not attack one person, once. It tries with every visitor who has the right version. An attack like this does not have to be reliable. It only needs traffic.",
 "Тестова маса с телефон и 21 реални опита, които се редят един по един: 18 спират, 3 минават. После масата се превръща в поток от посетители.",
 "Locked-off test bench, then a pull back to the flow of visitors.", "Neutral and factual; do not dramatize the numbers.",
 [("a virtual iPhone", "A test device is prepared on a bench."), ("twenty one attempts", "Attempts run one after another and are counted."), ("succeeded three times", "Three marks remain; eighteen stop."), ("harmless system file", "One plain file is read."), ("have not seen the attackers succeed", "The cookie attempt ends without a result."), ("changed the kit slightly", "In the lab, one small part is changed."), ("the attackers are close", "The distance to the cookie file becomes very short."), ("every visitor", "Many phones open the same page."), ("It only needs traffic", "A few of many attempts pass.")],
 ["IV"]),
("Fourteen hours",
 "Поправката вече съществува от две седмици. След публикуването на кода нападателите са готови за около 14 часа.",
 "Aha 3: надпревара между две изтегляния.",
 "The strangest part is that the fix already existed. On December fourteenth, Apple released it, in iOS twenty seven point three. Three days later, the matching change in the WebKit code became public. On December twenty seventh, a researcher published a working exploit. And about fourteen hours after that, it was running on live websites. Not in a laboratory. On pages with real visitors. So this was never a race against an unknown flaw. The flaw was known, and the repair was ready. It was a race between two downloads. The attackers were downloading the exploit. And your phone still had to download the fix.",
 "Една и съща нощ на два екрана: вляво кодът тръгва, вдясно телефон на нощно шкафче чака с неинсталиран ъпдейт. Реален часовник между тях.",
 "Two places, one clock, one continuous timeline.", "Steady build; clear dates.",
 [("the fix already existed", "The finished repair is shown first."), ("On December fourteenth", "iOS 27.3 is released."), ("Three days later", "The code change becomes visible to everyone."), ("December twenty seventh", "The working exploit is published."), ("about fourteen hours", "The clock runs through one night."), ("pages with real visitors", "Ordinary visitors open the page in the morning."), ("the repair was ready", "The update waits on a phone beside a bed."), ("between two downloads", "Two downloads move toward the same phone.")],
 ["IV", "AP"]),
("The fix is also a map",
 "Отвореният код се поправя с тест. Прочетен обратно, тестът показва къде е била дупката.",
 "Всеки ъпдейт има двама читатели.",
 "Why would anyone make the repair public? Because WebKit is open source. Many people can study it, test it, and improve it. And when engineers repair a bug, they often add a test, to make sure it never comes back. That is good engineering. But read the test in the other direction, and it tells you what used to be broken. Researchers saw the attackers adapt several of these public tests, and run them on visitors' phones, inside a hidden frame. A test like that can answer one question. Has this phone been updated yet? The researchers saw no sign that these tests succeeded. But the lesson remains. Each security update has two readers. One uses it to close the door. The other uses it to find out where the door is.",
 "Инженерен чертеж на поправена врата. Инженерът чете чертежа и затваря; същият чертеж, обърнат, води друг към още непоправените врати.",
 "One drawing, read from two opposite sides.", "Thoughtful. No blame toward open source.",
 [("WebKit is open source", "Many readers examine the same drawing."), ("they often add a test", "A test is attached to the repaired place."), ("That is good engineering", "The test passes on a repaired door."), ("in the other direction", "The same drawing is turned around."), ("inside a hidden frame", "A tiny invisible frame runs the test on a phone."), ("Has this phone been updated yet", "Updated phones answer yes; one answers no."), ("two readers", "Two people hold the same page."), ("close the door", "One closes the door."), ("where the door is", "The other marks it.")],
 ["IV", "GEN"]),
("Tested on strangers",
 "449 промени за три дни, 40 за един час, изпробвани върху хора, които просто са отворили страница.",
 "Нападателите работят като софтуерен екип, но върху чужди телефони.",
 "And the attackers did not wait until it was finished. Researchers at Report URI kept capturing the kit, at first every five minutes. Over three days, they counted at least four hundred and forty nine changes. Forty of them came in a single hour. One version added cookie upload. Another repaired the attackers' own mistake. Then, for almost eleven hours, the hidden frame tried one bug after another, on people who had simply opened a page. Look at it from a distance, and it resembles any modern software team. Release. Measure. Correct. Release again. There is only one difference. These test users never agreed to be part of the test.",
 "Работно бюро през нощта и жива лента с версии, която расте. Всяка нова версия стига до истински човек с телефон във влака от SHOT01.",
 "Travel along the growing line of versions and arrive at the passenger.", "Controlled pace; short pauses in Release, Measure, Correct.",
 [("every five minutes", "A capture is taken at a steady rhythm."), ("four hundred and forty nine changes", "The line of versions grows to 449."), ("in a single hour", "One hour becomes dense: 40 changes."), ("added cookie upload", "One version adds a path for cookies."), ("the attackers' own mistake", "A faulty line is corrected."), ("almost eleven hours", "The night passes while tests keep changing."), ("Release. Measure. Correct", "The loop runs once, step by step."), ("never agreed", "The passenger looks at a normal page, unaware.")],
 ["IV"]),
("One supplier, many websites",
 "Страницата зарежда чужди скриптове. Един пробит доставчик стига до сайтовете на 178 организации за ден.",
 "Опасността не е в самия код, а в начина, по който стига до хората.",
 "So far, the kit has been seen on a small number of websites. The bigger danger is delivery. A modern web page is rarely one program. It often loads scripts from other companies, for statistics, for advertising, for experiments. And such a script can act with the same trust as the page itself. In November, according to the researchers, attackers compromised one supplier like that. In a single day, visitors to the websites of one hundred and seventy eight organizations were exposed to older iPhone attack kits. In the same month, by their estimate, about one in three iPhones ran the versions that this new kit targets. Many have been updated since. But put those two facts together. One trusted supplier, and millions of phones. That is why the researchers raised the alarm before the attack was finished.",
 "Познат новинарски сайт, разглобен на части, всяка от различен доставчик. Една част се сменя и промяната тръгва по всички сайтове, които я ползват.",
 "From one page outward to the many pages that share the same part.", "Measured concern, no panic.",
 [("a small number of websites", "A few pages are marked."), ("rarely one program", "One page separates into its real parts."), ("scripts from other companies", "Each part shows a different origin."), ("the same trust as the page", "A foreign part sits inside the page with full access."), ("compromised one supplier", "One shared part changes."), ("one hundred and seventy eight organizations", "The change appears on 178 websites."), ("one in three iPhones", "One of three phones has an affected version."), ("Many have been updated since", "Some of those phones update."), ("raised the alarm", "The chain is stopped in view, before it completes.")],
 ["IV", "GEN"]),
("Close the door, cancel the wristbands",
 "Какво наистина пази: версия 27.3.1 или по-нова, изход от всички устройства, по-малко чужди скриптове.",
 "Зрителят знае какво да направи още днес.",
 "So what really protects you? First, the update. The kit targets iOS twenty seven point zero through twenty seven point two point one. The main flaw is fixed in iOS twenty seven point three. The researchers recommend twenty seven point three point one, or later. Open Settings, General, Software Update, and look at the number yourself. Do not only wait for it to happen. Apple's software chief once said that automatic updates start rolling out one to four weeks after a release. Here, the attackers needed fourteen hours. Second, if you think you visited the wrong page, cancel the wristbands. In your important accounts, find the option to sign out of all devices. And if you build websites, remove every outside script you do not need.\n\nSo, can a web page reach through the glass? On an old version, it can try, and sometimes it may succeed. On an updated phone, this door is closed. Your iPhone has strong walls. But walls age. A security update is not a new feature. It is the moment the wall is rebuilt. And on this wall, the last brick is a button that only you can press.",
 "Същият влак, същата ръка. Отваря Settings, проверява номера и обновява. Вътре стената се затваря, старите гривни угасват. Камерата излиза обратно през стъклото.",
 "Reverse of SHOT01: from inside the phone back out through the glass.", "Practical first, then calm and final.",
 [("First, the update", "The passenger opens Settings."), ("twenty seven point three point one", "The version number is checked."), ("Do not only wait", "A scheduled update is shown still waiting."), ("needed fourteen hours", "Fourteen hours are set against one to four weeks."), ("cancel the wristbands", "Old sessions go dark."), ("sign out of all devices", "One option ends every session."), ("remove every outside script", "A page keeps only the parts it needs."), ("reach through the glass", "The hidden process meets the glass again."), ("this door is closed", "The gap is closed and the attempt stops."), ("the wall is rebuilt", "The repaired place becomes part of the wall."), ("only you can press", "A thumb presses the button; the camera leaves through the glass.")],
 ["IV", "AP"]),
]
# Visuals approved by the Director on 02.01.2027. Concept, idea, camera, one direction per cue (same order as the anchors in S).
V = [
("C", "Картата и слоевете заедно: сайтът праща страницата, някой друг праща червен код, телефонът се отваря на слоеве и кодът слиза през тях.", "Follow the request along the map, enter the phone, then hold on the opening layers.",
 ["A tap on the phone sends a cyan request to the website.", "The page returns along the cyan route and plays a video normally.", "A second red sender appears; its route enters the same page.", "The view returns to the single tap: one action, two routes.", "The red packet is captured again and again, each time with changed code.", "Two identical phones differ only in the iOS version number.", "The phone opens into layers and the red thread stops above the sandbox wall."]),
("C", "Един ден като кръг около сайта. Горе е една жълта точка: паролата. После десетки зелени точки: записът се показва при всяка заявка.", "Circle slowly around the website at the centre; end close on one green record.",
 ["The password lock appears and dims: it is not the target.", "A thin ring opens around the website: one day.", "One amber check lights at the top of the ring.", "The amber check becomes a green wristband shaped record.", "The record moves on and each new point only shows itself.", "Password and code appear together at the single amber point.", "The record receives its real name: session cookie.", "Green points appear one after another around the whole ring.", "The camera closes on the record: it carries the check, no face or name."]),
("B", "Акаунтът на три етажа: вход, отворени входове, акаунт. Новата парола сменя само горния. Копието е на втория.", "Stable layered view; move down one floor at a time.",
 ["A red twin separates from the green record.", "The red twin reaches the account from a far point on the map.", "It enters on the middle floor; password and code stay untouched above.", "The lock on the top floor changes and an amber wave stays on that floor.", "On the middle floor the red copy keeps working.", "Password and code are shown together, both on the top floor only.", "A green wave crosses the middle floor and every record, copy included, goes dark."]),
("A", "Страницата е горен слой. Кодът може да рисува, да пуска видео и да говори със сървъри, но отскача от стената над файловете.", "Side view of the layers; the camera follows each packet down and back.",
 ["A page arrives on the map and is placed alone on the top layer.", "The sandbox wall lights up beneath it.", "Three cyan routes leave the page: draw, play, talk.", "A packet falls toward messages and bounces off the wall.", "The page divides into separate glass rooms, one per website.", "A packet from the video room hits the wall of the email room.", "Both walls, below and between, are seen in one frame.", "Several packets bounce; every wall holds."]),
("B", "Гмуркане от страницата в паметта на браузъра. Девет клетки са негови, десетата е чужда. Тя светва в червено.", "One continuous dive from the page into the memory grid, ending on a single cell.",
 ["The page lifts and the engine layer beneath becomes visible.", "The camera dives until single memory cells are readable.", "Nine cells fill and a check stops the next write at the border.", "The check mark at the border flickers and lets one value pass.", "The tenth cell, outside the border, turns red.", "The crossed border is outlined; the term appears once.", "The changed cell redirects an arrow the engine was following.", "The engine follows the new arrow and its layer slowly turns red."]),
("A", "Горе всеки сайт има заключено чекмедже. Камерата слиза под пода: долу всички записи са в един шкаф.", "One vertical move down through the floor.",
 ["From the red cell the view pulls back: the browser layer is open, the floor below is closed.", "A second red tool joins the first.", "A route starts toward the floor below.", "The packet tries a drawer upstairs and the lock holds.", "The packet turns down and the camera goes through the floor with it.", "The Safari cookie file appears.", "A short look up: four separate locked drawers.", "A look down: the same four records in one cabinet.", "Both floors are seen together: the rule above, the route below."]),
("A", "21 писти към една стена. 18 спират, 3 минават. После пистите се превръщат в поток от посетители.", "Locked view on the lanes and the counter; pull back at the end.",
 ["One test phone stands behind the wall.", "Twenty one lanes run one after another and the counter climbs.", "Three lanes continue through the wall.", "The three lanes end at one plain system file.", "The route toward cookies fades before it arrives; no result.", "In a separate lab frame one small part is swapped.", "The lab route reaches the cookie file; the live route stays short of it.", "The lanes multiply into a stream of visitors.", "In the stream a few red lanes keep getting through."]),
("A", "Две изтегляния към един телефон. Поправката тръгва първа, но чака да я пуснеш. Атаката идва за 14 часа.", "One map, two routes, one clock; travel with the faster packet.",
 ["The green fix already stands on the map.", "Dec 14 lights at the start of the green route.", "Dec 17: the code change becomes visible to everyone.", "Dec 27: the red route starts.", "The clock counts to 14 while the red packet travels.", "The red route reaches pages with visitors.", "The green packet waits at a closed gate marked waiting for you.", "Both routes end at the same phone."]),
("A", "Един поправен ред код в средата. Наляво го чете човек, който затваря врата. Надясно го чете друг, който я търси.", "Start on the one repaired line, then widen to both readers.",
 ["Many small cursors read the same open code.", "A test mark is attached to the repaired line.", "The test turns green.", "The same line is mirrored and its light turns toward the weakness.", "A tiny hidden frame on a page carries the test to a phone.", "Phones answer yes or no.", "Two routes leave the same line, left and right.", "On the left a phone locks.", "On the right a searching lens finds an open phone."]),
("B", "Кръг: пусни, измери, поправи. Прилича на нормален екип, докато не видиш, че в средата стоят истински хора.", "Ride the loop, then turn toward its centre.",
 ["A steady pulse captures the kit.", "A counter climbs to 449.", "Forty changes light up together inside one hour.", "A version arrives with a new route for cookies.", "A broken segment of the loop is repaired.", "The loop keeps turning while the night clock runs.", "The three stations light in the spoken order.", "The camera turns to the centre: ordinary phones, unaware."]),
("A", "Един скрипт в средата и 178 сайта около него. Скриптът се сменя и вълната стига до всички.", "Start inside one page, pull out until all 178 sites are visible.",
 ["Only a few points on the map are red.", "One page separates into its parts.", "The parts show that they come from different companies.", "One outside part has the same access as the page.", "The shared script changes colour at its source.", "The wave reaches 178 website nodes.", "One of three phones in a row carries a targeted version.", "Some of those phones turn green.", "The chain is frozen before the last link closes."]),
("A", "Слоевете от началото. Дупката се затваря, старите входове угасват и телефонът се сглобява обратно.", "Reverse of the opening: from the layers back out to a whole phone.",
 ["The layers from the opening return, with the gap still open.", "The version number is checked against 27.3.1.", "An automatic update is still waiting in line.", "Fourteen hours are set beside one to four weeks on one scale.", "The records on the middle floor are selected.", "One action switches them all off.", "Outside parts leave a page one by one.", "The red packet meets the wall again.", "The gap is closed and the packet bounces.", "New cells complete the wall.", "The layers fold into one phone and a single button waits for a tap."]),
]
assert len(V) == len(S) and all(len(v[3]) == len(s[7]) for v, s in zip(V, S))
S = [s[:4] + (v[1], v[2], s[6], [(a, d) for (a, _), d in zip(s[7], v[3])], s[8]) for s, v in zip(S, V)]

SHORTS = [("Why a new password may not save you", ["SHOT03"], "Someone can be inside your account after you change the password."),
          ("The attack that went underneath the rule", ["SHOT06"], "One website cannot read another website's cookies. So the attackers tried a different floor."),
          ("The fix is also a map", ["SHOT09"], "Every security update has two readers."),
          ("A race between two downloads", ["SHOT08"], "The repair was ready for two weeks. The attackers needed about fourteen hours.")]
SRC = {"IV": "iVerify + Report URI, 31.12.2026: https://www.iverify.com/blog/attackers-build-d0wnp0ur-ios-27-exploit-kit",
       "AP": "Apple, iOS 27.3 (CVE-2026-132519): https://support.apple.com/en-us/150141 и iOS 27.3.1: https://support.apple.com/en-us/150281",
       "LIMITS": "Няма потвърдени жертви. Часовата зона на часовете не е посочена в източника, затова казваме само около 14 часа. Кой стои зад атаката и имената на сайтовете не влизат във филма.",
       "GEN": "Общо техническо знание за браузъри, сесии и памет. Без конкретни числа."}

PACKAGING = """## Заглавие и thumbnail: три посоки

1. **How One Website Visit Can Hack an iPhone** (препоръчано). Thumbnail: палец докосва обикновен линк, от другата страна на стъклото друга ръка копира гривна. Текст: `JUST ONE TAP`
2. **Why a New Password Won't Save Your Account**. Thumbnail: сменена ключалка на входа, а копието вече е вътре. Текст: `ALREADY INSIDE`
3. **Hackers Needed 14 Hours. Your iPhone Needed an Update.** Thumbnail: два екрана и един часовник. Текст: `14 HOURS`

Заглавие 1 важи за телефон без поправката. Това се казва още в първата минута.
"""

norm = lambda s: re.sub(r"[^a-z0-9]+", " ", s.lower()).strip()
words = lambda s: len(s.split())
secs = lambda s: round(words(s) / WPM * 60)
clock = lambda t: f"{t // 60}:{t % 60:02d}"
for n, s in enumerate(S, 1):
    at = -1
    for anchor, direction in s[7]:
        i = norm(s[3]).find(norm(anchor), at + 1)
        assert i > at, (n, anchor, "missing or out of order")
        at = i
        assert len(direction) >= 10

def script():
    t, out = 0, []
    total = sum(secs(s[3]) for s in S)
    out.append(f"# EP009: {TITLE}\n\n**Одобрено от Director:** сценарий и заглавие на 01.01.2027, визуални концепции на 02.01.2027. Гласът е на английски. Фактите са сверени отново на 02.01.2027. "
               f"{len(S)} SHOT-а, {sum(words(s[3]) for s in S)} думи, около {clock(total)} по темпото на EP00722. Точното време идва от гласа.\n")
    out.append("**Обещание към зрителя:** ще разбереш как една страница може да стигне до входовете ти, защо новата парола не стига и кое наистина те пази.\n")
    for n, s in enumerate(S, 1):
        out.append(f"## SHOT{n:02d} · {s[0]}\n\n`{clock(t)}–{clock(t + secs(s[3]))}` · {s[1]}\n\n" + "\n".join("> " + p if p else ">" for p in s[3].split("\n")) +
                   f"\n\n**Ново за зрителя:** {s[2]}\n\n**Какво виждаме (концепция {V[n - 1][0]}):** {s[4]}\n\n**Източник:** {', '.join(s[8])}\n")
        t += secs(s[3])
    out.append("""## Карта на стойността

| Минута | Нова идея |
| --- | --- |
""" + "\n".join(f"| {clock(sum(secs(x[3]) for x in S[:i]))} | {s[2]} |" for i, s in enumerate(S)) + "\n")
    out.append(PACKAGING)
    out.append("## Клипове, изрязани направо от филма\n\n" + "\n".join(f"- SHOT{k[0][4:]}: {a}" for a, k, _ in SHORTS) + "\n")
    out.append("## Източници\n\n" + "\n".join(f"- **{k}**: {v}" for k, v in SRC.items()) + "\n")
    return "\n".join(out)

def package():
    return {"schemaVersion": "mediaos.episode-package.v1",
        "episode": {"episodeKey": "EP009", "title": TITLE, "language": "en",
            "audience": "English-speaking iPhone owners, software engineers and technical professionals interested in security and system architecture.",
            "targetDurationSeconds": sum(secs(s[3]) for s in S), "subjectCluster": "Browser security and session architecture"},
        "sourceApproval": {"script": "DIRECTOR_APPROVED", "visualStoryline": "DIRECTOR_APPROVED",
            "approvalNotes": "Facts checked against iVerify, Report URI and Apple. No confirmed victims. No exploit instructions."},
        "visualIdentity": {"styleReference": "Layers and live map: animated technical graphics",
            "continuityRules": "One dark navy world. A live map of requests leads to the phone; the phone opens into layers. Red = attack, green = your record and repaired parts, cyan = normal request, amber = control. Every movement shows a step of the mechanism; a new event every 2 to 4 seconds. Restrained glow, no slides, no toys, no real places. Never show exploit code, real domains or real victims; cookie theft from a real person is always shown as an attempt. 1920x1080, 30 fps. HEAR then SEE from approved voice alignment."},
        "shots": [{"shotKey": f"SHOT{n:02d}", "title": s[0], "editorialDurationSeconds": secs(s[3]), "narration": s[3], "voiceDirection": VOICE + s[6],
            "visualGoal": s[2] + " " + s[4], "startingFrame": "One phone on a dark map, before the tap." if n == 1 else f"Exact last frame of SHOT{n - 1:02d}.",
            "cameraDirection": s[5], "visualBeats": [{"beatId": f"SHOT{n:02d}-B{i:02d}", "cueAnchor": a, "direction": d} for i, (a, d) in enumerate(s[7], 1)],
            "transition": "End on the whole, updated phone." if n == len(S) else "Live match cut in the same world."} for n, s in enumerate(S, 1)],
        "shortsCandidates": [{"title": a, "shotKeys": k, "hook": h} for a, k, h in SHORTS]}

(HERE / "SCRIPT.md").write_text(script(), encoding="utf-8")
if "--approved" in sys.argv:
    (HERE / "EP009_package.json").write_text(json.dumps(package(), ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
print([(words(s[3]), secs(s[3]), len(s[7])) for s in S], sum(words(s[3]) for s in S), clock(sum(secs(s[3]) for s in S)))
