import {test} from 'node:test';
import assert from 'node:assert/strict';
import {IDS,LEAD,HOLD,requireTimeline,shot04State} from './src/episodes/ep0072/shot04Timing.ts';
import {BOXES,architectureMarkup} from './src/episodes/ep0072/shot04Architecture.ts';
// Synthetic fixture ONLY. Real production cues require the selected approved voice.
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
test('six cue-driven lessons, no secret outside the secure boundary, fixed card/terminal anchors',()=>{
 const labels=['Private key','Verify signature','Public keys only','Fresh challenge','Old response ≠ fresh proof','Authenticity'];
 for(let i=0;i<IDS.length;i++){
  const cue=cues[IDS[i]],a=architectureMarkup(cue-1,t),b=architectureMarkup(cue+25,t);
  assert.ok(!a.includes(labels[i]),labels[i]+' appeared early');
  assert.ok(b.includes(labels[i]),labels[i]+' absent');
 }
 for(let f=0;f<t.duration;f++){
  const m=architectureMarkup(f,t);
  assert.equal(m,architectureMarkup(f,t));
  assert.ok(m.includes('font-family="Manrope Variable"'));
  assert.ok(m.includes('x="980" y="260" width="840" height="360"'));
  assert.ok(!/filter=|<filter|<pattern|radialGradient|linearGradient|sci-fi/.test(m));
  if(m.includes('Private key'))assert.ok(m.indexOf('Private key')>m.indexOf('data-boundary="secure-chip"')&&m.indexOf('Private key')<m.indexOf('</g>',m.indexOf('Private key')));
  assert.ok((m.match(/data-packet="public-data"/g)||[]).length<=2);
 }
 const challenge=architectureMarkup(1080,t);
 assert.ok(challenge.includes('data-route="left"')&&challenge.includes('data-route="right"'));
 assert.ok(challenge.includes('Challenge')&&challenge.includes('Signed proof'));
 const last=architectureMarkup(1799,t);
 assert.ok(last.includes('Authenticity')&&last.includes('Confidentiality')&&last.includes('Encrypt contents'));
 assert.ok(last.includes('Signing is not purchase encryption'));
 const boxes=Object.values(BOXES);for(let i=0;i<boxes.length;i++){const a=boxes[i];assert.ok(a.x>=90&&a.y>=260&&a.x+a.w<=1830&&a.y+a.h<=950);for(const b of boxes.slice(i+1))assert.ok(a.x+a.w<=b.x||b.x+b.w<=a.x||a.y+a.h<=b.y||b.y+b.h<=a.y);}
});
