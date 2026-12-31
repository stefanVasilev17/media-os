import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {SHOT01_BEATS,SHOT01_STORY_END,shot01Clock} from './src/episodes/ep00722/shot01Timing.ts';

const NARRATION="Imagine the math that proves your Visa card is real just broke. You tap for coffee. The terminal still says: approved. That math is called RSA, and chip cards can use it to prove they are genuine. Visa-branded payments happen about nine hundred million times a day. If RSA falls, a public key could reveal the private key behind it. So, is your money still safe? The answer may surprise you. Let's follow your payment.";
// Synthetic frames for a 32 s voice: each anchor placed by its position in the text.
const duration=960,starts=SHOT01_BEATS.map(b=>Math.round(NARRATION.indexOf(b.anchor)/NARRATION.length*(duration-20)));
const cues=starts.map((startFrame,i)=>({beatId:`beat-${i+1}`,startFrame,endFrame:starts[i+1]??duration}));

test('every anchor is spoken exactly once and in order',()=>{
 let last=-1;for(const {anchor} of SHOT01_BEATS){const i=NARRATION.indexOf(anchor);assert.ok(i>last,anchor);assert.equal(NARRATION.indexOf(anchor,i+1),-1,anchor);last=i;}
});
test('each story moment lands on its spoken word and time never runs backwards',()=>{
 const clock=shot01Clock(cues,duration);
 SHOT01_BEATS.forEach((b,i)=>assert.equal(clock(starts[i]),b.story,b.anchor));
 assert.equal(clock(duration-1),SHOT01_STORY_END);
 for(let f=1;f<duration;f++)assert.ok(clock(f)>clock(f-1));
});
test('missing, renamed or disordered cues stop the render',()=>{
 assert.throws(()=>shot01Clock(undefined,duration));assert.throws(()=>shot01Clock(cues.slice(1),duration));
 assert.throws(()=>shot01Clock(cues.map((c,i)=>i===3?{...c,beatId:'beat-9'}:c),duration));
 assert.throws(()=>shot01Clock(cues.map((c,i)=>i===3?{...c,startFrame:5}:c),duration));
});
test('the numbers on screen are a real RSA example',()=>{
 const pow=(b,e,n)=>{let r=1n;b=BigInt(b);for(let i=0;i<e;i++)r=r*b%BigInt(n);return Number(r);};
 assert.equal(17*23,391);assert.equal(3*235%(16*22),1);assert.equal(pow(42,235,391),342);assert.equal(pow(342,3,391),42);
 const scene=readFileSync(new URL('./src/episodes/ep00722/shot01Worlds.ts',import.meta.url),'utf8');
 for(const n of ["'42'","'342'","'391'","'17'","'23'"])assert.ok(scene.includes(n),n);
});
