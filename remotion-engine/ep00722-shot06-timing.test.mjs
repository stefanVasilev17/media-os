import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {SHOT06_BEATS,SHOT06_STORY_END,shot06Clock} from './src/episodes/ep00722/shot06Timing.ts';

const shot=JSON.stringify(JSON.parse(readFileSync(new URL('../docs/episodes/ep00722/EP00722_package.json',import.meta.url),'utf8')));
const NARRATION="Stealing one private key compromises that key. A practical general break of RSA would be a different kind of emergency. If recovering private keys from their public counterparts became feasible at scale, replacing affected keys with more keys of the same vulnerable kind would not solve the underlying problem. The weakness would live in the mathematical assumption, not just in one damaged chip.\n\nReturn to the coffee shop in our hypothetical crisis. An affected RSA signature might still pass its mathematical check while no longer proving genuine origin. And a compromised certificate signing key can affect the identities certified beneath it, not just one card. The terminal has not necessarily stopped functioning. Its ability to rely on that particular evidence has changed. That is a trust failure.";
// Synthetic frames: the voice starts at frame 54, each anchor placed by its position in the text.
const duration=1811,starts=SHOT06_BEATS.map(b=>54+Math.round(NARRATION.indexOf(b.anchor)/NARRATION.length*1750));
const cues=starts.map((startFrame,i)=>({beatId:`beat-${i+1}`,startFrame,endFrame:starts[i+1]??duration}));

test('the approved narration and every anchor match the imported package',()=>{
 assert.ok(shot.includes(JSON.stringify(NARRATION).slice(1,-1)));let last=-1;
 for(const {anchor} of SHOT06_BEATS){const i=NARRATION.indexOf(anchor);assert.ok(i>last,anchor);assert.equal(NARRATION.indexOf(anchor,i+1),-1,anchor);assert.ok(shot.includes(`"${anchor}"`),anchor);last=i;}
});
test('each story moment lands on its spoken word and time never runs backwards',()=>{
 const clock=shot06Clock(cues,duration);assert.equal(clock(0),0);assert.equal(clock(54),54);
 SHOT06_BEATS.forEach((b,i)=>assert.equal(clock(starts[i]),b.story,b.anchor));
 assert.equal(clock(duration-1),SHOT06_STORY_END);
 for(let f=1;f<duration;f++)assert.ok(clock(f)>clock(f-1));
});
test('missing, renamed or disordered cues stop the render',()=>{
 assert.throws(()=>shot06Clock(undefined,duration));assert.throws(()=>shot06Clock(cues.slice(1),duration));
 assert.throws(()=>shot06Clock(cues.map((c,i)=>i===3?{...c,beatId:'beat-9'}:c),duration));
 assert.throws(()=>shot06Clock(cues.map((c,i)=>i===3?{...c,startFrame:5}:c),duration));
});
test('every number on the lane is a product of two different primes and none repeats',()=>{
 const src=readFileSync(new URL('./src/episodes/ep00722/shot06Lane.ts',import.meta.url),'utf8');
 const pairs=JSON.parse(src.match(/PAIRS[^=]*= (\[\[.*?\]\]);/)[1]);const prime=n=>{for(let d=2;d*d<=n;d++)if(n%d===0)return false;return n>1;};
 assert.equal(pairs.length,20);assert.deepEqual(pairs[0],[17,23]);
 for(const [p,q] of pairs)assert.ok(prime(p)&&prime(q)&&p<q,`${p}x${q}`);assert.equal(new Set(pairs.map(([p,q])=>p*q)).size,20);
});
