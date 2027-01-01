import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {SHOT10_BEATS,SHOT10_STORY_END,shot10Clock} from './src/episodes/ep00722/shot10Timing.ts';

const shot=JSON.stringify(JSON.parse(readFileSync(new URL('../docs/episodes/ep00722/EP00722_package.json',import.meta.url),'utf8')));
const NARRATION="Visa’s developer guide describes a different use of RSA. Its public key encrypts a randomly generated AES key, while AES protects the sensitive API message itself. This is separate from our coffee payment. The guide specifies two thousand and forty eight bit RSA with OAEP, alongside AES in Galois Counter Mode. Here, RSA protects a secret rather than proving a card’s identity.\n\nStrong AES cannot save that extra layer if its key protection fails. If someone has the protected message and can recover the AES key through the hypothetical RSA break, the contents become exposed without breaking AES itself. Contrast that with RSA signatures in secure connections, where the direct problem is identity. The same broken algorithm has different consequences depending on its role.";
// Synthetic frames: the voice starts at frame 54, each anchor placed by its position in the text.
const duration=1501,starts=SHOT10_BEATS.map(b=>54+Math.round(NARRATION.indexOf(b.anchor)/NARRATION.length*1446));
const cues=starts.map((startFrame,i)=>({beatId:`beat-${i+1}`,startFrame,endFrame:starts[i+1]??duration}));

test('the approved narration and every anchor match the imported package',()=>{
 assert.ok(shot.includes(JSON.stringify(NARRATION).slice(1,-1)));let last=-1;
 for(const {anchor} of SHOT10_BEATS){const i=NARRATION.indexOf(anchor);assert.ok(i>last,anchor);assert.equal(NARRATION.indexOf(anchor,i+1),-1,anchor);assert.ok(shot.includes(`"${anchor}"`),anchor);last=i;}
});
test('each story moment lands on its spoken word and time never runs backwards',()=>{
 const clock=shot10Clock(cues,duration);assert.equal(clock(0),0);assert.equal(clock(54),54);
 SHOT10_BEATS.forEach((b,i)=>assert.equal(clock(starts[i]),b.story,b.anchor));
 assert.equal(clock(duration-1),SHOT10_STORY_END);
 for(let f=1;f<duration;f++)assert.ok(clock(f)>clock(f-1));
});
test('missing, renamed or disordered cues stop the render',()=>{
 assert.throws(()=>shot10Clock(undefined,duration));assert.throws(()=>shot10Clock(cues.slice(1),duration));
 assert.throws(()=>shot10Clock(cues.map((c,i)=>i===3?{...c,beatId:'beat-9'}:c),duration));
 assert.throws(()=>shot10Clock(cues.map((c,i)=>i===3?{...c,startFrame:5}:c),duration));
});
test('the message reads again only after the key is recovered, and AES is never shown as broken',()=>{
 const read=f=>readFileSync(new URL('./src/episodes/ep00722/'+f,import.meta.url),'utf8'),kit=read('shot10Kit.ts'),n=k=>Number(kit.match(new RegExp(k+' = (\\d+)'))[1]),story=a=>SHOT10_BEATS.find(b=>b.anchor.includes(a)).story;
 assert.ok(n('RECOVER')>=story('can recover the AES key')&&n('EXPOSE')>n('RECOVER')&&n('EXPOSE')<story('without breaking AES'));
 assert.ok(n('FAKE')>=story('where the direct problem is identity'));
 const all=read('shot10Laptops.ts')+read('Shot10GeneratedScene.tsx');assert.ok(all.includes('AES NOT BROKEN'));assert.ok(!/AES (was |is )?BROKEN|AES breaks/i.test(all));
});
