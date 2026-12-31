"""Builds the EP00722 import file from the exported EP0072 source. Usage: build_package.py SOURCE.json OUT.json [--approved]
Without --approved the file is a draft that MediaOS refuses to import. Use the flag only after the Director approves the texts."""
import hashlib, json, re, sys

raw = json.load(open(sys.argv[1], encoding='utf-8'))
text = raw[0]['original_source_text'] if isinstance(raw, list) else json.dumps(raw)
assert hashlib.sha256(text.encode()).hexdigest() == 'acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b', 'not the EP0072 source'
d = json.loads(text); approved = '--approved' in sys.argv

NEW = {
 'SHOT01': ('The math behind your Visa card just broke', 33,
  "Imagine the math that proves your Visa card is real just broke. You tap for coffee. The terminal still says: approved. That math is called RSA, and chip cards can use it to prove they are genuine. Visa-branded payments happen about nine hundred million times a day. If RSA falls, a public key could reveal the private key behind it. So, is your money still safe? The answer may surprise you. Let's follow your payment.",
  [('Imagine the math', 'Matte Visa card in a night cafe.'), ('just broke', 'The card shatters.'), ('You tap for coffee', 'The cracked card taps the terminal.'),
   ('approved', 'The terminal turns green.'), ('That math is called RSA', 'Through the chip: 42 enters the private key gate.'), ('prove they are genuine', 'The public key gate restores 42: genuine.'),
   ('payments happen about', 'Rise above the Earth.'), ('nine hundred million', 'The counter reaches 901,000,000.'), ('If RSA falls', 'The public number 391 fills the frame.'),
   ('reveal the private key', '391 breaks into 17 and 23; the private key lights up.'), ('is your money still safe', 'Back to the broken card with the question.'),
   ('The answer may surprise you', 'Dive into the payment line.'), ('follow your payment', 'Arrive at the payment network.')]),
 'SHOT02': ('Your money is not inside Visa', 36,
  "Here is the first surprise. Your money is not inside Visa. When you tap, the terminal sends out a question: can this card pay? The shop's payment provider picks it up. Visa carries it to your bank. And normally, your bank decides. So the word approved hides two questions. Is this card real? And is this purchase allowed? A real card can still be declined. And approved does not mean the money has moved. That comes later. But the first question can be answered right here, by this tiny chip.",
  [('Your money is not inside Visa', 'Separate the account at the bank from the Visa network.'), ('the terminal sends out a question', 'The question leaves the terminal.'),
   ('payment provider picks it up', 'The provider appears on the route.'), ('Visa carries it to your bank', 'Representative route through Visa to the issuing bank.'), ('your bank decides', 'The issuer decides, not Visa.'),
   ('Is this card real', 'First question: authenticity.'), ('is this purchase allowed', 'Second question: authorization.'), ('A real card can still be declined', 'Genuine card, declined purchase.'),
   ('the money has moved', 'Settlement is a separate later step.'), ('this tiny chip', 'Focus on the chip.')]),
 'SHOT03': ('How a terminal trusts a stranger', 33,
  "How can a terminal trust a card it has never seen, without calling your bank? It does not keep a list of every card's secrets. Instead, the card shows its papers: a chain of digital certificates, each one signed by someone more trusted. At the top is a key the terminal already knows. If every signature checks out, it can trust your card's public key. That proves the card, not the payment. And those signatures can use RSA. Break RSA, and the papers can be forged.",
  [('a card it has never seen', 'Terminal meets an unknown card; supported local check only.'), ('a list of every card', 'No store of card secrets.'), ('the card shows its papers', 'Certificates unfold from the chip.'),
   ('each one signed by someone more trusted', 'Climb the certificate chain.'), ('a key the terminal already knows', 'The trusted root key inside the terminal.'), ('If every signature checks out', 'Each link is verified in order.'),
   ('That proves the card, not the payment', 'Authenticity stays separate from authorization.'), ('the papers can be forged', 'Hypothetical forged certificate passes.')]),
 'SHOT04': ('The secret that never leaves the chip', 42,
  "But papers can be copied. So the terminal sets a test. It sends the chip a fresh, unpredictable number. Inside the chip is a private key, designed never to leave. The chip signs the number, and sends back only the signature. The terminal checks it with the public key. It matches. The card is genuine. Now imagine a thief recorded that answer. Next time, the number is different, so the old answer fails. One terminal can check card after card, without storing a single secret. But it all rests on one promise: nobody can work out the private key from the public one. So, what is stopping them?",
  [('papers can be copied', 'A copied certificate set appears.'), ('a fresh, unpredictable number', 'The terminal sends a new challenge.'), ('designed never to leave', 'The private key stays inside the chip boundary.'),
   ('The chip signs the number', 'The private key signs the challenge.'), ('checks it with the public key', 'Public verification at the terminal.'), ('The card is genuine', 'The restored number matches.'),
   ('a thief recorded that answer', 'An old answer is stored.'), ('the old answer fails', 'A new challenge rejects the old answer.'), ('card after card', 'Many cards, one terminal, no secrets stored.'),
   ('it all rests on one promise', 'Everything narrows to the public and private pair.'), ('what is stopping them', 'The public number fills the view and leads to SHOT05.')]),
}
norm = lambda s: re.sub(r'\s+', ' ', s.lower()).strip()
d['episode'].update(episodeKey='EP00722', title='Could Visa Survive If RSA Encryption Was Broken?')
state = 'DIRECTOR_APPROVED' if approved else 'DRAFT'
d['sourceApproval'] = {'script': state, 'visualStoryline': state, 'approvalNotes': 'New cut of EP0072. SHOT01-04 rewritten with Visa as the hook; SHOT05-12 keep the EP0072 text. EP0072 stays locked and unchanged. SHOT02-04 still need three visual proposals each.'}
d['visualIdentity'].update(styleReference='Architectural Thinking TIER++ / matte 3D payment world', continuityRules='One continuous matte 3D world with depth of field and one flying camera. No flat side by side cards, no neon glow, no glossy lacquer. Objects show what the algorithm does. Hypothetical RSA break only; no claim that all of Visa runs on RSA; no invented Visa internals. 1920x1080, 30 fps. HEAR then SEE from approved voice alignment.')
for s in d['shots']:
    if s['shotKey'] in NEW:
        title, sec, narration, beats = NEW[s['shotKey']]; k = s['shotKey']
        s.update(title=title, editorialDurationSeconds=sec, narration=narration, visualGoal='Matte 3D world: show the mechanism named in the narration, one idea at a time.', startingFrame='Cafe opening on the card.' if k == 'SHOT01' else 'Continue from the exact last frame of the previous SHOT.',
                 cameraDirection='One flying camera with depth of field.', transition='End on the subject that opens the next SHOT.',
                 visualBeats=[{'beatId': f'{k}-B{i:02d}', 'cueAnchor': a, 'direction': v} for i, (a, v) in enumerate(beats, 1)])
    last = -1; n = norm(s['narration'])
    for b in s['visualBeats']:
        a = norm(b['cueAnchor']); assert n.count(a) == 1, (s['shotKey'], a, n.count(a)); assert n.index(a) > last, (s['shotKey'], a); last = n.index(a); assert len(b['direction']) >= 10
d['shots'][3]['voiceDirection'] = d['shots'][1]['voiceDirection']
d['episode']['targetDurationSeconds'] = sum(s['editorialDurationSeconds'] for s in d['shots'])
open(sys.argv[2], 'w', encoding='utf-8').write(json.dumps(d, ensure_ascii=False, indent=2) + '\n')
print(state, len(d['shots']), 'SHOTs', d['episode']['targetDurationSeconds'], 's'); [print(k, len(v[2].split()), 'words', len(v[3]), 'beats') for k, v in NEW.items()]
