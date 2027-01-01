import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {SHOT08_BEATS,SHOT08_STORY_END,shot08Clock} from './src/episodes/ep00722/shot08Timing.ts';

const shot=JSON.stringify(JSON.parse(readFileSync(new URL('../docs/episodes/ep00722/EP00722_package.json',import.meta.url),'utf8')));
const NARRATION="Here is the second layer. In a typical online EMV flow, the chip can generate a transaction specific cryptogram for the issuer. This uses a symmetric secret, separate from the RSA signing key. The proof travels through the payment network with the transaction data. At the other end, the issuer can verify it using its own corresponding secret information. This check is not RSA.\n\nA valid looking RSA signature cannot substitute for a valid issuer cryptogram. Recovering an RSA key alone does not reveal the separate symmetric secret. But even a genuine cryptogram is not proof that you personally agreed to a purchase. Cardholder verification and risk controls have their own roles. A broken algorithm is therefore not the same as unlimited access to everyone’s money.";
// Synthetic frames: the voice starts at frame 54, each anchor placed by its position in the text.
const duration=1771,starts=SHOT08_BEATS.map(b=>54+Math.round(NARRATION.indexOf(b.anchor)/NARRATION.length*1716));
const cues=starts.map((startFrame,i)=>({beatId:`beat-${i+1}`,startFrame,endFrame:starts[i+1]??duration}));

test('the approved narration and every anchor match the imported package',()=>{
 assert.ok(shot.includes(JSON.stringify(NARRATION).slice(1,-1)));let last=-1;
 for(const {anchor} of SHOT08_BEATS){const i=NARRATION.indexOf(anchor);assert.ok(i>last,anchor);assert.equal(NARRATION.indexOf(anchor,i+1),-1,anchor);assert.ok(shot.includes(`"${anchor}"`),anchor);last=i;}
});
test('each story moment lands on its spoken word and time never runs backwards',()=>{
 const clock=shot08Clock(cues,duration);assert.equal(clock(0),0);assert.equal(clock(54),54);
 SHOT08_BEATS.forEach((b,i)=>assert.equal(clock(starts[i]),b.story,b.anchor));
 assert.equal(clock(duration-1),SHOT08_STORY_END);
 for(let f=1;f<duration;f++)assert.ok(clock(f)>clock(f-1));
});
test('missing, renamed or disordered cues stop the render',()=>{
 assert.throws(()=>shot08Clock(undefined,duration));assert.throws(()=>shot08Clock(cues.slice(1),duration));
 assert.throws(()=>shot08Clock(cues.map((c,i)=>i===3?{...c,beatId:'beat-9'}:c),duration));
 assert.throws(()=>shot08Clock(cues.map((c,i)=>i===3?{...c,startFrame:5}:c),duration));
});
test('the card, the bank and the terminal show the same code and the fake card never gets it',()=>{
 const read=f=>readFileSync(new URL('./src/episodes/ep00722/'+f,import.meta.url),'utf8'),pay=read('shot08Pay.ts');
 const code=JSON.parse(read('shot08Wheels.ts').match(/CODE = (\[[^\]]+\])/)[1]).join('');
 const real=pay.slice(pay.indexOf('export const REAL'),pay.indexOf('export const FAKE')),fake=pay.slice(pay.indexOf('export const FAKE'),pay.indexOf('/** The cafe terminal'));
 assert.ok(real.includes(`'${code}'`)&&real.includes('APPROVED'));assert.ok(!fake.includes(code)&&!fake.includes('APPROVED')&&fake.includes('DECLINED'));
});
