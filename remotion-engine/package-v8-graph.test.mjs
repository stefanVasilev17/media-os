import {test} from 'node:test';
import assert from 'node:assert/strict';
import {syntheticSimpleProofPlan} from './scene-plan-schema.mjs';
import {v8BaseNodes,v8Cues,validatePackageV8Graph,projectPackageV8Frame,v8PacketPoint} from './package-v8-graph.mjs';
const plan={...syntheticSimpleProofPlan(),resultWidth:360};
const timing=Object.fromEntries(Array.from({length:6},(_,i)=>['SHOT04-B0'+(i+1),90+i*30]));
const graph=()=>({version:'11111111-1111-4111-8111-111111111111',shot:'22222222-2222-4222-8222-222222222222',voiceSha256:'a'.repeat(64),frames:270,cueIds:v8Cues(timing,270).map(c=>c.id),nodes:v8BaseNodes(plan)});
test('original object geometry and exact provider phase boundaries',()=>{
 const g=graph();assert.equal(g.nodes.length,15);assert.equal(g.nodes.find(n=>n.id==='v8-result').properties.width,450);
 assert.deepEqual(v8Cues(timing,270)[0],{id:'beat-1',startFrame:54,endFrame:89});
 assert.deepEqual(v8Cues(timing,270).at(-1),{id:'beat-7',startFrame:240,endFrame:269});
 const p=projectPackageV8Frame(g,plan,timing,270,140);
 for(const n of g.nodes.filter(n=>n.kind==='container'))assert.deepEqual(p.box(n.id),{visible:true,opacity:1,transform:undefined,color:undefined,text:undefined});
 assert.deepEqual(p.warp(2,768,410),[768,410]);assert.deepEqual(p.warp(1,476,554),[476,554]);
 assert.equal(p.path(2,[['M',768,410],['L',768,467]],'M768 410V467'),'M768 410V467');
});
test('selective edits and connected geometry, other visual objects unchanged',()=>{
 const g=graph();const v=g.nodes.find(n=>n.id==='v8-verifier');v.properties.scale=1.2;v.properties.color='#4FEFF2';
 const p=projectPackageV8Frame(g,plan,timing,270,140);
 assert.equal(p.box('v8-verifier').color,'#4FEFF2');assert.match(p.box('v8-verifier').transform,/matrix\(1\.2 0 0 1\.2 0 0\)/);
 assert.equal(p.box('v8-card-2').transform,undefined);assert.equal(p.box('v8-result').transform,undefined);
 assert.ok(p.warp(2,768,410)[1]>410);assert.deepEqual(p.warp(2,768,554),[768,554]);
 assert.notEqual(p.path(2,[['M',768,410],['L',768,467]],'M768 410V467'),'M768 410V467');
});
test('rejects unsupported legacy properties, invalid timing and identity changes',()=>{
 for(const patch of [g=>g.nodes[0].properties.metalness=.5,g=>g.nodes[0].id='v8-unknown',g=>g.nodes.pop()&&g.nodes.splice(g.nodes.findIndex(n=>n.id==='v8-proof-1'),1),g=>g.nodes.find(n=>n.id==='v8-arrow-1').properties.to='v8-verifier']){
  const g=graph();patch(g);assert.throws(()=>validatePackageV8Graph(g,plan,timing,270));
 }
 assert.throws(()=>v8Cues({...timing,'SHOT04-B01':54},270));
});

test('frame 155 verifier resize leaves proof packet and trail on untouched lower arc',()=>{
 const g=graph(),seed=projectPackageV8Frame(g,plan,timing,270,155);
 const v=g.nodes.find(n=>n.id==='v8-verifier');v.properties.scale=1.2;v.properties.color='#FF00AA';
 const edited=projectPackageV8Frame(g,plan,timing,270,155),points=[[768,554],[768,410]];
 const t=(5/29/.67-.12)/.76,smooth=x=>x*x*(3-2*x);
 const warp=(x,y)=>edited.warp(2,x,y);
 for(const progress of [smooth(t),smooth(Math.max(0,t-.11))]){
  const original=v8PacketPoint(points,progress);
  assert.ok(original[1]>520);
  assert.deepEqual(v8PacketPoint(points,progress,(x,y)=>seed.warp(2,x,y)),original);
  assert.notDeepEqual(v8PacketPoint(points.map(([x,y])=>warp(x,y)),progress),original);
  assert.deepEqual(v8PacketPoint(points,progress,warp),original);
 }
 assert.deepEqual(v8PacketPoint(points,1,warp),edited.warp(2,768,410));
 assert.notDeepEqual(v8PacketPoint(points,1,warp),v8PacketPoint(points,1));
 assert.deepEqual(v8PacketPoint([...points].reverse(),1,warp),[768,554]);
});
