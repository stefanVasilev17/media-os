import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {SHOT07_BEATS,SHOT07_STORY_END,shot07Clock} from './src/episodes/ep00722/shot07Timing.ts';

const shot=JSON.stringify(JSON.parse(readFileSync(new URL('../docs/episodes/ep00722/EP00722_package.json',import.meta.url),'utf8')));
const NARRATION="Now the engineers face a difficult choice. Affected local verification cannot simply be treated as trustworthy. Where the rules and capabilities allow, a payment path could require stronger online checks; another path might need to be suspended. A shop with poor connectivity could then lose the ability to accept some payments. The cost of protecting customers may be reduced availability, even though the hardware still works.";
// Synthetic frames: the voice starts at frame 54, each anchor placed by its position in the text.
const duration=971,starts=SHOT07_BEATS.map(b=>54+Math.round(NARRATION.indexOf(b.anchor)/NARRATION.length*864));
const cues=starts.map((startFrame,i)=>({beatId:`beat-${i+1}`,startFrame,endFrame:starts[i+1]??duration}));

test('the approved narration and every anchor match the imported package',()=>{
 assert.ok(shot.includes(NARRATION));let last=-1;
 for(const {anchor} of SHOT07_BEATS){const i=NARRATION.indexOf(anchor);assert.ok(i>last,anchor);assert.equal(NARRATION.indexOf(anchor,i+1),-1,anchor);assert.ok(shot.includes(`"${anchor}"`),anchor);last=i;}
});
test('each story moment lands on its spoken word and time never runs backwards',()=>{
 const clock=shot07Clock(cues,duration);assert.equal(clock(0),0);assert.equal(clock(54),54);
 SHOT07_BEATS.forEach((b,i)=>assert.equal(clock(starts[i]),b.story,b.anchor));
 assert.equal(clock(duration-1),SHOT07_STORY_END);
 for(let f=1;f<duration;f++)assert.ok(clock(f)>clock(f-1));
});
test('missing, renamed or disordered cues stop the render',()=>{
 assert.throws(()=>shot07Clock(undefined,duration));assert.throws(()=>shot07Clock(cues.slice(1),duration));
 assert.throws(()=>shot07Clock(cues.map((c,i)=>i===3?{...c,beatId:'beat-9'}:c),duration));
 assert.throws(()=>shot07Clock(cues.map((c,i)=>i===3?{...c,startFrame:5}:c),duration));
});
test('the shop that cannot reach the bank never shows an approved payment',()=>{
 const src=readFileSync(new URL('./src/episodes/ep00722/shot07Shop.ts',import.meta.url),'utf8');
 const part=n=>src.match(new RegExp(`const ${n}: Screen\\[\\] = (.*);`))[1];
 assert.ok(part('ONLINE').includes('APPROVED'));assert.ok(!part('REMOTE').includes('APPROVED'));
 for(const n of ['ONLINE','REMOTE']){const at=[...part(n).matchAll(/\{a: (\d+)/g)].map(m=>+m[1]);assert.ok(at.length>3&&at.every((a,k)=>!k||a>at[k-1]));}
});
