import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {SHOT09_BEATS,SHOT09_STORY_END,shot09Clock} from './src/episodes/ep00722/shot09Timing.ts';

const shot=JSON.stringify(JSON.parse(readFileSync(new URL('../docs/episodes/ep00722/EP00722_package.json',import.meta.url),'utf8')));
const NARRATION="Even with a valid cryptogram, a failed communication channel can stop the payment before the issuer receives it. The terminal, acquiring systems and network must all function. Imagine the issuer check still works, but the communication channel loses its trusted identity. The bank cannot rely on that path. The problem is no longer the chip itself. It is the system around it.";
// Synthetic frames: the voice starts at frame 54, each anchor placed by its position in the text.
const duration=925,starts=SHOT09_BEATS.map(b=>54+Math.round(NARRATION.indexOf(b.anchor)/NARRATION.length*870));
const cues=starts.map((startFrame,i)=>({beatId:`beat-${i+1}`,startFrame,endFrame:starts[i+1]??duration}));

test('the approved narration and every anchor match the imported package',()=>{
 assert.ok(shot.includes(JSON.stringify(NARRATION).slice(1,-1)));let last=-1;
 for(const {anchor} of SHOT09_BEATS){const i=NARRATION.indexOf(anchor);assert.ok(i>last,anchor);assert.equal(NARRATION.indexOf(anchor,i+1),-1,anchor);assert.ok(shot.includes(`"${anchor}"`),anchor);last=i;}
});
test('each story moment lands on its spoken word and time never runs backwards',()=>{
 const clock=shot09Clock(cues,duration);assert.equal(clock(0),0);assert.equal(clock(54),54);
 SHOT09_BEATS.forEach((b,i)=>assert.equal(clock(starts[i]),b.story,b.anchor));
 assert.equal(clock(duration-1),SHOT09_STORY_END);
 for(let f=1;f<duration;f++)assert.ok(clock(f)>clock(f-1));
});
test('missing, renamed or disordered cues stop the render',()=>{
 assert.throws(()=>shot09Clock(undefined,duration));assert.throws(()=>shot09Clock(cues.slice(1),duration));
 assert.throws(()=>shot09Clock(cues.map((c,i)=>i===3?{...c,beatId:'beat-9'}:c),duration));
 assert.throws(()=>shot09Clock(cues.map((c,i)=>i===3?{...c,startFrame:5}:c),duration));
});
test('the bank check never fails; only the path and the caller lose trust, on the spoken word',()=>{
 const read=f=>readFileSync(new URL('./src/episodes/ep00722/'+f,import.meta.url),'utf8'),call=read('shot09Call.ts'),road=read('shot09Road.ts'),kit=read('shot09Kit.ts');
 assert.ok(call.includes("'WORKING', OK")&&road.includes("'READY', OK"));assert.ok(!/MATCH|WRONG CODE/.test(call+road));
 assert.equal(Number(kit.match(/LOST = (\d+)/)[1]),SHOT09_BEATS.find(b=>b.anchor.includes('loses its trusted identity')).story);
});
