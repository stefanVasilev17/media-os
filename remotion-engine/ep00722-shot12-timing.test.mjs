import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {APPROVED,CAFE,CRISIS,CURVE,DSA,EARLY,FAIL,HOME,KEM,PAIR,RESTORED,RISK,SHOPS,SHOT12_BEATS,SHOT12_STORY_END,shot12Clock,STOPPED} from './src/episodes/ep00722/shot12Timing.ts';

const shot=JSON.stringify(JSON.parse(readFileSync(new URL('../docs/episodes/ep00722/EP00722_package.json',import.meta.url),'utf8')));
const NARRATION="This ability to change cryptography while maintaining secure operation is called crypto agility. NIST has standardized post quantum mechanisms: ML-KEM for key establishment and ML-DSA for signatures. Each has a different job. A sufficiently capable quantum computer could also threaten elliptic curve cryptography, so swapping RSA for another traditional public key algorithm is not a universal quantum solution. Migration needs preparation before a crisis.\n\nSo, could Visa survive? Potentially, yes. Your coffee payment could still be approved if its remaining protections and trusted paths were intact. Other payments might have to stop. Because the strongest payment architecture is not one that depends on mathematics never failing. It is one that can survive when its mathematics must be replaced.";
// Synthetic frames: the voice starts at frame 54, each anchor placed by its position in the text.
const duration=1855,starts=SHOT12_BEATS.map(b=>54+Math.round(NARRATION.indexOf(b.anchor)/NARRATION.length*1800));
const cues=starts.map((startFrame,i)=>({beatId:`beat-${i+1}`,startFrame,endFrame:starts[i+1]??duration}));

test('the approved narration and every anchor match the imported package',()=>{
 assert.ok(shot.includes(JSON.stringify(NARRATION).slice(1,-1)));let last=-1;
 for(const {anchor} of SHOT12_BEATS){const i=NARRATION.indexOf(anchor);assert.ok(i>last,anchor);assert.equal(NARRATION.indexOf(anchor,i+1),-1,anchor);assert.ok(shot.includes(`"${anchor}"`),anchor);last=i;}
});
test('each story moment lands on its spoken word and time never runs backwards',()=>{
 const clock=shot12Clock(cues,duration);assert.equal(clock(0),0);assert.equal(clock(54),54);
 SHOT12_BEATS.forEach((b,i)=>assert.equal(clock(starts[i]),b.story,b.anchor));
 assert.equal(clock(duration-1),SHOT12_STORY_END);
 for(let f=1;f<duration;f++)assert.ok(clock(f)>clock(f-1));
});
test('missing, renamed or disordered cues stop the render',()=>{
 assert.throws(()=>shot12Clock(undefined,duration));assert.throws(()=>shot12Clock(cues.slice(1),duration));
 assert.throws(()=>shot12Clock(cues.map((c,i)=>i===3?{...c,beatId:'beat-9'}:c),duration));
 assert.throws(()=>shot12Clock(cues.map((c,i)=>i===3?{...c,startFrame:5}:c),duration));
});
test('the key events follow their words, in the order of the story',()=>{
 const story=a=>SHOT12_BEATS.find(b=>b.anchor.includes(a)).story;
 assert.equal(KEM,story('ML-KEM'));assert.ok(CURVE>=story('elliptic')&&CURVE<SHOPS);assert.ok(EARLY>=story('Migration')&&EARLY+14<CRISIS,'the change comes before the crisis');
 assert.ok(APPROVED>story('coffee')&&APPROVED<story('Other payments'));assert.ok(STOPPED>=story('Other payments')&&STOPPED<PAIR);assert.ok(RESTORED<=story('must be replaced'));
 const all=[KEM,DSA,RISK,CURVE,SHOPS,EARLY,CRISIS,CAFE,APPROVED,STOPPED,PAIR,FAIL,RESTORED,HOME,SHOT12_STORY_END];all.slice(1).forEach((v,k)=>assert.ok(v>all[k]));
});
