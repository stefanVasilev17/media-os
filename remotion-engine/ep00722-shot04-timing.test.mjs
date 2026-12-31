import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {SHOT04_BEATS,SHOT04_STORY_END,shot04Clock} from './src/episodes/ep00722/shot04Timing.ts';

const shot=JSON.stringify(JSON.parse(readFileSync(new URL('../docs/episodes/ep00722/EP00722_package.json',import.meta.url),'utf8')));
const NARRATION="But papers can be copied. So the terminal sets a test. It sends the chip a fresh, unpredictable number. Inside the chip is a private key, designed never to leave. The chip signs the number, and sends back only the signature. The terminal checks it with the public key. It matches. The card is genuine. Now imagine a thief recorded that answer. Next time, the number is different, so the old answer fails. One terminal can check card after card, without storing a single secret. But it all rests on one promise: nobody can work out the private key from the public one. So, what is stopping them?";
// Synthetic frames: the voice starts at frame 54, each anchor placed by its position in the text.
const duration=1314,starts=SHOT04_BEATS.map(b=>54+Math.round(NARRATION.indexOf(b.anchor)/NARRATION.length*1260));
const cues=starts.map((startFrame,i)=>({beatId:`beat-${i+1}`,startFrame,endFrame:starts[i+1]??duration}));

test('the approved narration and every anchor match the imported package',()=>{
 assert.ok(shot.includes(NARRATION));let last=-1;
 for(const {anchor} of SHOT04_BEATS){const i=NARRATION.indexOf(anchor);assert.ok(i>last,anchor);assert.equal(NARRATION.indexOf(anchor,i+1),-1,anchor);assert.ok(shot.includes(`"${anchor}"`),anchor);last=i;}
});
test('each story moment lands on its spoken word and time never runs backwards',()=>{
 const clock=shot04Clock(cues,duration);assert.equal(clock(0),0);assert.equal(clock(54),54);
 SHOT04_BEATS.forEach((b,i)=>assert.equal(clock(starts[i]),b.story,b.anchor));
 assert.equal(clock(duration-1),SHOT04_STORY_END);
 for(let f=1;f<duration;f++)assert.ok(clock(f)>clock(f-1));
});
test('missing, renamed or disordered cues stop the render',()=>{
 assert.throws(()=>shot04Clock(undefined,duration));assert.throws(()=>shot04Clock(cues.slice(1),duration));
 assert.throws(()=>shot04Clock(cues.map((c,i)=>i===3?{...c,beatId:'beat-9'}:c),duration));
 assert.throws(()=>shot04Clock(cues.map((c,i)=>i===3?{...c,startFrame:5}:c),duration));
});
test('the challenge numbers are a real RSA example and an old answer fails a new number',()=>{
 const pow=(b,e,n)=>{let r=1;for(let i=0;i<e;i++)r=r*b%n;return r;};
 assert.equal(pow(42,235,391),342);assert.equal(pow(342,3,391),42);assert.notEqual(pow(342,3,391),77);
 for(const m of [58,105,29,200,63,314])assert.equal(pow(pow(m,235,391),3,391),m);
 const kit=readFileSync(new URL('./src/episodes/ep00722/shot04Kit.ts',import.meta.url),'utf8');assert.ok(kit.includes('n: 391, e: 3, d: 235'));
});
