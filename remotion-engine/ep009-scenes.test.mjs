import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {buildSync} from 'esbuild';

const read=p=>readFileSync(new URL(p,import.meta.url),'utf8');
const load=async p=>{const r=buildSync({entryPoints:[new URL(p,import.meta.url).pathname],bundle:true,format:'esm',write:false});
 return import('data:text/javascript;base64,'+Buffer.from(r.outputFiles[0].text).toString('base64'));};
const {NARRATION}=await load('./src/episodes/ep009/narration.ts');
const {timeline,previewCues}=await load('./src/episodes/ep009/timeline.ts');
const pack=JSON.parse(read('../docs/episodes/ep009/EP009_package.json'));
const shots=pack.shots.map((s,i)=>['SHOT'+String(i+1).padStart(2,'0'),s]);

test('the scenes speak exactly the approved narration of the package',()=>{
 assert.equal(shots.length,12);assert.deepEqual(Object.keys(NARRATION),shots.map(([k])=>k));
 for(const [k,s] of shots){assert.equal(NARRATION[k].text,s.narration);assert.deepEqual(NARRATION[k].anchors,s.visualBeats.map(b=>b.cueAnchor));}
});
test('every phrase a scene waits for exists and keeps the order of the voice at any speaking rate',()=>{
 for(const [k] of shots){
  const src=read(`./src/episodes/ep009/Shot${k.slice(4)}GeneratedScene.tsx`),phrases=[...src.matchAll(/\b(?:say|end)\((['"])(.*?)\1/g)].map(m=>m[2]);
  assert.ok(phrases.length>=10,k);
  for(const rate of [12,16.5,21]){
   const {cues,total}=previewCues(k,rate),t=timeline(k,cues,total);let last=-1;
   for(const p of [...phrases].sort((a,b)=>NARRATION[k].text.toLowerCase().indexOf(a.toLowerCase())-NARRATION[k].text.toLowerCase().indexOf(b.toLowerCase()))){const f=t.say(p);assert.ok(f>=last&&f>=(k==='SHOT01'?0:54)&&f<total,`${k} ${p}`);last=f;}
  }
 }
});
test('a real cue is the exact frame of its anchor and wrong cues stop the render',()=>{
 for(const [k] of shots){const {cues,total}=previewCues(k,15),t=timeline(k,cues,total);NARRATION[k].anchors.forEach((a,i)=>assert.equal(t.say(a),cues[i].startFrame));
  assert.throws(()=>timeline(k,cues.slice(1),total),/CUE_COUNT/);assert.throws(()=>timeline(k,[...cues].reverse(),total),/CUE_ORDER/);}
});
test('twelve scenes are found by file name and no frame shows production text',()=>{
 const registry=read('./generate-factory-registry.mjs');assert.ok(registry);
 for(const [k] of shots){const src=read(`./src/episodes/ep009/Shot${k.slice(4)}GeneratedScene.tsx`);assert.match(src,new RegExp(`export const Shot${k.slice(4)}GeneratedScene = scene\\('${k}'`));
  const drawn=[...src.replace(/scene\('SHOT\d\d'/,'').matchAll(/'([^'\n]*)'/g)].map(m=>m[1]);
  for(const t of drawn)assert.doesNotMatch(t,/^(SHOT ?\d\d|debug|preview only)/i,`${k} ${t}`);}
});
test('the scenes pass the source safety check of the worker build',async()=>{
 const {validateFactoryTree}=await import('./validate-factory-scenes.mjs');assert.ok(await validateFactoryTree()>=16);
});
