import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {SHOT11_BEATS,SHOT11_STORY_END,shot11Clock} from './src/episodes/ep00722/shot11Timing.ts';

const shot=JSON.stringify(JSON.parse(readFileSync(new URL('../docs/episodes/ep00722/EP00722_package.json',import.meta.url),'utf8')));
const NARRATION="Changing one system is not enough if its partner cannot understand the replacement. Visa and its partners would need to locate affected cryptography across cards, terminals, certificates and software interfaces. Some devices may need updates or replacement. Each new mechanism must be tested with its counterpart. The challenge is coordination: restore secure paths without allowing the vulnerable ones back in.";
// Synthetic frames: the voice starts at frame 54, each anchor placed by its position in the text.
const duration=925,starts=SHOT11_BEATS.map(b=>54+Math.round(NARRATION.indexOf(b.anchor)/NARRATION.length*870));
const cues=starts.map((startFrame,i)=>({beatId:`beat-${i+1}`,startFrame,endFrame:starts[i+1]??duration}));

test('the approved narration and every anchor match the imported package',()=>{
 assert.ok(shot.includes(JSON.stringify(NARRATION).slice(1,-1)));let last=-1;
 for(const {anchor} of SHOT11_BEATS){const i=NARRATION.indexOf(anchor);assert.ok(i>last,anchor);assert.equal(NARRATION.indexOf(anchor,i+1),-1,anchor);assert.ok(shot.includes(`"${anchor}"`),anchor);last=i;}
});
test('each story moment lands on its spoken word and time never runs backwards',()=>{
 const clock=shot11Clock(cues,duration);assert.equal(clock(0),0);assert.equal(clock(54),54);
 SHOT11_BEATS.forEach((b,i)=>assert.equal(clock(starts[i]),b.story,b.anchor));
 assert.equal(clock(duration-1),SHOT11_STORY_END);
 for(let f=1;f<duration;f++)assert.ok(clock(f)>clock(f-1));
});
test('missing, renamed or disordered cues stop the render',()=>{
 assert.throws(()=>shot11Clock(undefined,duration));assert.throws(()=>shot11Clock(cues.slice(1),duration));
 assert.throws(()=>shot11Clock(cues.map((c,i)=>i===3?{...c,beatId:'beat-9'}:c),duration));
 assert.throws(()=>shot11Clock(cues.map((c,i)=>i===3?{...c,startFrame:5}:c),duration));
});
test('devices change after they are found, are tested after they change, and old RSA is refused on the spoken word',()=>{
 const read=f=>readFileSync(new URL('./src/episodes/ep00722/'+f,import.meta.url),'utf8'),table=read('shot11Table.ts'),list=k=>JSON.parse(table.match(new RegExp(k+' = (\\[[^\\]]+\\])'))[1]),story=a=>SHOT11_BEATS.find(b=>b.anchor.includes(a)).story;
 const flip=list('FLIP'),pair=list('PAIR');assert.ok(Math.min(...flip)>=story('Some devices'));assert.ok(Math.min(...pair)>=story('must be tested')&&Math.min(...pair)>Math.max(...flip)+14);
 const refused=Number(read('shot11Kit.ts').match(/REFUSED = (\d+)/)[1]);assert.ok(refused>=story('vulnerable ones')&&refused>Math.max(...pair));
});
