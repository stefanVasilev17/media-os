import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {SHOT05_BEATS,SHOT05_STORY_END,shot05Clock} from './src/episodes/ep00722/shot05Timing.ts';

const shot=JSON.stringify(JSON.parse(readFileSync(new URL('../docs/episodes/ep00722/EP00722_package.json',import.meta.url),'utf8')));
const NARRATION="Take two primes, seventeen and twenty three. Their product is three hundred and ninety one. Reversing this tiny example is easy. But a two thousand and forty eight bit RSA modulus has six hundred and seventeen decimal digits. This much larger number can be public. Finding its prime factors is intended to be extremely difficult. Recovering them would undermine the private key’s protection.";
// Synthetic frames: the voice starts at frame 54, each anchor placed by its position in the text.
const duration=971,starts=SHOT05_BEATS.map(b=>54+Math.round(NARRATION.indexOf(b.anchor)/NARRATION.length*864));
const cues=starts.map((startFrame,i)=>({beatId:`beat-${i+1}`,startFrame,endFrame:starts[i+1]??duration}));

test('the approved narration and every anchor match the imported package',()=>{
 assert.ok(shot.includes(NARRATION));let last=-1;
 for(const {anchor} of SHOT05_BEATS){const i=NARRATION.indexOf(anchor);assert.ok(i>last,anchor);assert.equal(NARRATION.indexOf(anchor,i+1),-1,anchor);assert.ok(shot.includes(`"${anchor}"`),anchor);last=i;}
});
test('each story moment lands on its spoken word and time never runs backwards',()=>{
 const clock=shot05Clock(cues,duration);assert.equal(clock(0),0);assert.equal(clock(54),54);
 SHOT05_BEATS.forEach((b,i)=>assert.equal(clock(starts[i]),b.story,b.anchor));
 assert.equal(clock(duration-1),SHOT05_STORY_END);
 for(let f=1;f<duration;f++)assert.ok(clock(f)>clock(f-1));
});
test('missing, renamed or disordered cues stop the render',()=>{
 assert.throws(()=>shot05Clock(undefined,duration));assert.throws(()=>shot05Clock(cues.slice(1),duration));
 assert.throws(()=>shot05Clock(cues.map((c,i)=>i===3?{...c,beatId:'beat-9'}:c),duration));
 assert.throws(()=>shot05Clock(cues.map((c,i)=>i===3?{...c,startFrame:5}:c),duration));
});
test('the numbers on screen are true: 391 factors as 17 x 23 and the long one has 617 digits and 2048 bits',()=>{
 assert.equal(17*23,391);assert.equal(391%19,11);assert.equal(391%21,13);assert.equal(391/23,17);
 const digits=readFileSync(new URL('./src/episodes/ep00722/shot05Galaxy.ts',import.meta.url),'utf8').match(/DIGITS = '(\d+)'/)[1];
 assert.equal(digits.length,617);assert.equal(BigInt(digits).toString(2).length,2048);
});
