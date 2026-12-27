import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {validateUniversalGraph} from './universal-scene-graph.mjs';
import {projectUniversalFrame} from './universal-scene-projection.mjs';
const pins={
  "src/episodes/ep002/Shot07CleanArchitectureWorld.tsx": "a599dccc2a46a155db2bd839d86b1dac9444fdb4",
  "src/episodes/ep002/Shot02PremiumLayout.ts": "54c22dbbab193845cb18737954bdfef71d362166",
  "src/episodes/ep002/Shot04VisualContract.ts": "0efea8a0ac8fde3292f9b78a55b63ce363a5dfdc",
  "src/episodes/ep002/Shot07VisualContract.ts": "39b69b9272d1abb094385e78cebd38d3c3fda9e6",
  "src/components/architectural-thinking/ATVisualPrimitives.tsx": "f815c849d1b77c7cbe609f74a15b8104e88a2ffe",
  "src/episodes/ep003/Shot04ReadWriteSplittingV1.tsx": "b42bf34cf194f144437986be3f09ff080e70ff74"
};
const nativePins={
  "ep003-director-locked-visual-sequence-11.json": "d18b80f035cc8ae55b496b746f74df7c893d6d2e",
  "src/cinematic-v4/catalog.ts": "bf7369a188509cd18da8afc6856d7d3a3f465fc8",
  "src/cinematic-v4/geometry.ts": "8c7ce49491ebb41578bad9f7f39c583d9e113d37",
  "src/cinematic-v4/Asset.tsx": "9ecc88a98954d9442e7cba3fcac25bb71624ec92",
  "src/cinematic-v3/StudioLighting.tsx": "828e490ffededfe84b354cbc95ea0326b617974f",
  "src/components/architectural-thinking/ATPremiumPaymentAssetsV4.tsx": "51d33fbbf5dcda46d10ea19a2f9be6c06d9a0d53"
};
const id='ep003-user-database@source-v1',sha='a599dccc2a46a155db2bd839d86b1dac9444fdb4';
const source=p=>readFileSync(new URL(p,import.meta.url),'utf8');
test('native adapter retains exact pinned database JSX; source approval remains separate',()=>{
 for(const [path,pin] of Object.entries({...pins,...nativePins})){
  const raw=Buffer.from(source(path),'utf8');
  assert.equal(createHash('sha1').update('blob '+raw.length+'\0').update(raw).digest('hex'),pin);
 }
 const original=source('src/episodes/ep002/Shot07CleanArchitectureWorld.tsx');
 const from=original.indexOf("    <div style={{...node('database'),...box(RED,");
 const to=original.indexOf("    <AbsoluteFill style={{zIndex:10,",from);
 assert.ok(from>=0&&to>from);
 const copy=source('src/universal/Ep003DatabaseSourceAdapter.tsx').split('{/* SOURCE_BLOCK_BEGIN */}\n')[1].split('\n{/* SOURCE_BLOCK_END */}')[0];
 assert.equal(copy,original.slice(from,to).trimEnd());
 const ep003=source('src/episodes/ep003/Shot04ReadWriteSplittingV1.tsx');
 const adapter=source('src/universal/Ep003DatabaseSourceAdapter.tsx');
 const locked=JSON.parse(source('ep003-director-locked-visual-sequence-11.json')).shots.find(s=>s.shotKey==='SHOT04');
 assert.equal(locked.directorLocked,true);
 assert.equal(locked.renderId,'4079729b-c1b3-405c-9a83-1ace0ef25641');
 assert.equal(locked.sha256,'61fd35dc6662b259818b6d29379b39948a7239fa6588f7c23a010b97a7a5a5f3');
 assert.equal(locked.frames,3841);assert.equal(locked.version,'V1');
 assert.ok(ep003.includes('previousWorldLastFrame:17933+3080-1'));
 assert.ok(adapter.includes('EP003_DATABASE_WORLD_START=17933+3080-1'));
 assert.ok(adapter.includes('worldFrame=EP003_DATABASE_WORLD_START+frame'));
 assert.ok(adapter.includes('shot07Ease(worldFrame,dbPulseStart,14)'));
});
const graph=()=>({version:'11111111-1111-4111-8111-111111111111',shot:'22222222-2222-4222-8222-222222222222',voiceSha256:'a'.repeat(64),frames:120,cueIds:['requestCue'],nodes:[
 {id:'group',kind:'group',properties:{x:100,y:50,scale:2}},
 {id:'card',kind:'container',parent:'group',properties:{x:20,y:10,width:350,height:180,text:'Request'}},
 {id:'db',kind:'asset',asset:{id,blobSha:sha},properties:{x:900,y:540}},
 {id:'request',kind:'connector',properties:{from:'card',to:'db',packet:'request',speed:1}},
 {id:'motion',kind:'animation',properties:{target:'card',property:'x',cue:'requestCue',keyframes:[{frame:10,value:20},{frame:30,value:60}]}},
 {id:'camera',kind:'camera',properties:{zoom:1.2}}
]});
const cues=[{id:'requestCue',startFrame:10,endFrame:30}];
const project=(g,f,c=cues)=>projectUniversalFrame(validateUniversalGraph(g,a=>a.id===id&&a.blobSha===sha),f,c,id,sha);
test('hierarchy, cue-linked keyframes, packet endpoints and camera are evaluated per frame',()=>{
 const g=graph(),a=project(g,20);
 assert.equal(a.visual[0].matrix[4],180);
 assert.equal(a.visual[0].matrix[5],70);
 assert.ok(a.connections[0].start[0]>180*1.2-192&&a.connections[0].start[1]>70*1.2-108);
 assert.ok(a.connections[0].end[0]<900*1.2-192&&a.connections[0].end[1]<540);
 assert.equal(project(g,31).visual[0].matrix[4],220);
 assert.equal(a.cameraMatrix[0],1.2);
 assert.equal(project(g,0).visual[0].matrix[4],140);
 assert.equal(g.nodes[1].properties.x,20);
});
test('reject unsupported rendering properties, duplicate tracks and forged cue ranges',()=>{
 let g=graph();g.nodes[1].properties.roughness=.5;assert.throws(()=>project(g,20));
 g=graph();g.nodes.push({...g.nodes[4],id:'motion2'});assert.throws(()=>project(g,20));
 assert.throws(()=>project(graph(),20,[{id:'requestCue',startFrame:21,endFrame:30}]));
 g=graph();g.nodes[2].asset.blobSha='b'.repeat(40);assert.throws(()=>project(g,20));
});

test('frame hold, transformed boundary connections and bounded composed transforms',()=>{
 const g=graph();g.nodes[0].properties={x:100,y:50,scale:2,rotationZ:Math.PI/2};
 const a=project(g,20),again=project(g,20);
 assert.deepEqual(a,again);
 assert.notDeepEqual(a.connections[0].start,a.visual[0].matrix.slice(4));
 const original=project(g,30).visual[0].matrix;
 assert.deepEqual(project(g,31).visual[0].matrix,original);
 g.nodes[4].properties.endFrame=30;
 assert.notDeepEqual(project(g,31).visual[0].matrix,original);
 const b=graph();b.nodes[0].properties.scale=20;b.nodes[1].properties.scale=20;
 assert.throws(()=>project(b,20));
});

test('native 3D candidate uses exact source identity, camera orbit, ports and rejects unsupported materials',()=>{
 const nativeSha='9ecc88a98954d9442e7cba3fcac25bb71624ec92';
 const profiles={'enterprise-server@4':{blobSha:nativeSha,ports:[[-.84,0,0],[.84,0,0]]},'database@1':{blobSha:nativeSha,ports:[[-.94,0,0],[.94,0,0]]}};
 const g=graph();
 g.nodes[2]={id:'db',kind:'asset',asset:{id:'database@1',blobSha:nativeSha},properties:{x:900,y:540,z:40,rotationX:.2,scale:1.2}};
 g.nodes.push({id:'server',kind:'asset',asset:{id:'enterprise-server@4',blobSha:nativeSha},properties:{x:500,y:300,rotationY:.3}});
 g.nodes.push({id:'response',kind:'connector',properties:{from:'db',to:'server',packet:'response'}});
 g.nodes[5].properties={rotationX:.2,rotationY:.3,zoom:1.2};
 const run=()=>projectUniversalFrame(validateUniversalGraph(g,a=>a.id===id&&a.blobSha===sha||profiles[a.id]?.blobSha===a.blobSha),20,cues,id,sha,profiles);
 const model=run();
 assert.equal(model.native3d.length,2);
 assert.deepEqual(model.native3d[0].position,[-.6,0,.4]);
 assert.equal(model.native3d[0].scale,1.2);
 assert.ok(Math.abs(model.camera.right[2])>.1);
 assert.ok(model.connections[1].start.every(Number.isFinite));
 g.nodes[2].properties.metalness=.5;assert.throws(run);
 delete g.nodes[2].properties.metalness;g.nodes[2].asset.blobSha='c'.repeat(40);assert.throws(run);
});
