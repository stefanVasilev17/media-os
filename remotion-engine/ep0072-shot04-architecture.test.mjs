import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {IDS,LEAD,HOLD,requireTimeline,shot04State} from './src/episodes/ep0072/shot04Timing.ts';
import {lesson,routes} from './src/episodes/ep0072/shot04Architecture.ts';
// Synthetic fixture only. The review workflow verifies the real approved voice independently.
const cues=Object.fromEntries(IDS.map((x,i)=>[x,[165,320,650,1020,1280,1620][i]]));
const t=requireTimeline(cues,1800);
test('exact first-frame hold and smooth finite transition',()=>{
 for(let f=0;f<HOLD;f++)assert.equal(shot04State(f,t).predecessorOpacity,1);
 let prev=1;
 for(let f=HOLD;f<LEAD;f++){const s=shot04State(f,t);assert.ok(s.predecessorOpacity<=prev);assert.ok(prev-s.predecessorOpacity<.05);assert.equal(s.narrationAllowed,false);prev=s.predecessorOpacity;}
 assert.equal(shot04State(53,t).predecessorOpacity,0);
 assert.equal(shot04State(54,t).narrationAllowed,true);
});
test('rejects missing, unordered or out-of-range provider cues',()=>{
 assert.throws(()=>requireTimeline({...cues,'SHOT04-B03':320},1800));
 assert.throws(()=>requireTimeline({...cues,'SHOT04-B06':1800},1800));
 assert.throws(()=>requireTimeline({...cues,'SHOT04-B01':53},1800));
 assert.throws(()=>requireTimeline({'SHOT04-B01':165},1800));
});
test('six cue-driven lessons and bounded public packets',()=>{
 for(let i=0;i<IDS.length;i++){
  const cue=cues[IDS[i]];
  assert.equal(shot04State(cue-1,t).phase,i);
  assert.equal(shot04State(cue+25,t).phase,i+1);
  assert.notEqual(lesson(i).title,lesson(i+1).title);
 }
 for(let f=0;f<t.duration;f++){
  const {phase,clock}=shot04State(f,t),paths=routes(phase,clock);
  assert.ok(paths.length<=2);
  for(const p of paths){assert.ok(p.progress>=0&&p.progress<=1);assert.doesNotMatch(p.label,/key|secret/i);}
 }
 assert.deepEqual(routes(4,.25).map(p=>[p.direction,p.label]),[['left','Challenge'],['right','Signed proof']]);
 assert.equal(routes(4,.25)[1].progress,0);
 assert.equal(routes(4,.75)[0].progress,1);
 assert.match(lesson(6).description,/Signing proves authenticity\. Encryption protects contents\./);
 const scene=readFileSync(new URL('./src/episodes/ep0072/Shot04GeneratedScene.tsx',import.meta.url),'utf8');
 assert.doesNotMatch(scene,/<svg|dangerouslySetInnerHTML/);
 assert.match(scene,/data-boundary="secure-chip".*Private key · stays in the chip/);
});
