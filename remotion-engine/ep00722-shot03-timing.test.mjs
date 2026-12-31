import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {SHOT03_BEATS,SHOT03_STORY_END,shot03Clock} from './src/episodes/ep00722/shot03Timing.ts';

const shot=JSON.stringify(JSON.parse(readFileSync(new URL('../docs/episodes/ep00722/EP00722_package.json',import.meta.url),'utf8')));
const NARRATION="How can a terminal trust a card it has never seen, without calling your bank? It does not keep a list of every card's secrets. Instead, the card shows its papers: a chain of digital certificates, each one signed by someone more trusted. At the top is a key the terminal already knows. If every signature checks out, it can trust your card's public key. That proves the card, not the payment. And those signatures can use RSA. Break RSA, and the papers can be forged.";
// Synthetic frames: the voice starts at frame 54, each anchor placed by its position in the text.
const duration=1050,starts=SHOT03_BEATS.map(b=>54+Math.round(NARRATION.indexOf(b.anchor)/NARRATION.length*990));
const cues=starts.map((startFrame,i)=>({beatId:`beat-${i+1}`,startFrame,endFrame:starts[i+1]??duration}));

test('the approved narration and every anchor match the imported package',()=>{
 assert.ok(shot.includes(NARRATION));let last=-1;
 for(const {anchor} of SHOT03_BEATS){const i=NARRATION.indexOf(anchor);assert.ok(i>last,anchor);assert.equal(NARRATION.indexOf(anchor,i+1),-1,anchor);assert.ok(shot.includes(`"${anchor}"`),anchor);last=i;}
});
test('each story moment lands on its spoken word and time never runs backwards',()=>{
 const clock=shot03Clock(cues,duration);assert.equal(clock(0),0);assert.equal(clock(54),54);
 SHOT03_BEATS.forEach((b,i)=>assert.equal(clock(starts[i]),b.story,b.anchor));
 assert.equal(clock(duration-1),SHOT03_STORY_END);
 for(let f=1;f<duration;f++)assert.ok(clock(f)>clock(f-1));
});
test('missing, renamed or disordered cues stop the render',()=>{
 assert.throws(()=>shot03Clock(undefined,duration));assert.throws(()=>shot03Clock(cues.slice(1),duration));
 assert.throws(()=>shot03Clock(cues.map((c,i)=>i===3?{...c,beatId:'beat-9'}:c),duration));
 assert.throws(()=>shot03Clock(cues.map((c,i)=>i===3?{...c,startFrame:5}:c),duration));
});
