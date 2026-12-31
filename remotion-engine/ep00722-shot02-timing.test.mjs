import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {SHOT02_BEATS,SHOT02_STORY_END,shot02Clock} from './src/episodes/ep00722/shot02Timing.ts';

const shot=JSON.stringify(JSON.parse(readFileSync(new URL('../docs/episodes/ep00722/EP00722_package.json',import.meta.url),'utf8')));
const NARRATION="Here is the first surprise. Your money is not inside Visa. When you tap, the terminal sends out a question: can this card pay? The shop's payment provider picks it up. Visa carries it to your bank. And normally, your bank decides. So the word approved hides two questions. Is this card real? And is this purchase allowed? A real card can still be declined. And approved does not mean the money has moved. That comes later. But the first question can be answered right here, by this tiny chip.";
// Synthetic frames: the voice starts at frame 54, each anchor placed by its position in the text.
const duration=1134,starts=SHOT02_BEATS.map(b=>54+Math.round(NARRATION.indexOf(b.anchor)/NARRATION.length*1070));
const cues=starts.map((startFrame,i)=>({beatId:`beat-${i+1}`,startFrame,endFrame:starts[i+1]??duration}));

test('the approved narration and every anchor match the imported package',()=>{
 assert.ok(shot.includes(NARRATION));let last=-1;
 for(const {anchor} of SHOT02_BEATS){const i=NARRATION.indexOf(anchor);assert.ok(i>last,anchor);assert.equal(NARRATION.indexOf(anchor,i+1),-1,anchor);assert.ok(shot.includes(`"${anchor}"`),anchor);last=i;}
});
test('each story moment lands on its spoken word and time never runs backwards',()=>{
 const clock=shot02Clock(cues,duration);assert.equal(clock(0),0);assert.equal(clock(54),54);
 SHOT02_BEATS.forEach((b,i)=>assert.equal(clock(starts[i]),b.story,b.anchor));
 assert.equal(clock(duration-1),SHOT02_STORY_END);
 for(let f=1;f<duration;f++)assert.ok(clock(f)>clock(f-1));
});
test('missing, renamed or disordered cues stop the render',()=>{
 assert.throws(()=>shot02Clock(undefined,duration));assert.throws(()=>shot02Clock(cues.slice(1),duration));
 assert.throws(()=>shot02Clock(cues.map((c,i)=>i===3?{...c,beatId:'beat-9'}:c),duration));
 assert.throws(()=>shot02Clock(cues.map((c,i)=>i===3?{...c,startFrame:5}:c),duration));
});
