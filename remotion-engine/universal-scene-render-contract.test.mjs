import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {decodeUniversalRender,hasUniversalRender} from './universal-scene-render-contract.mjs';
import {validateRevisionRenderJob} from './revision-worker-preflight.mjs';
const id=n=>String(n).padStart(8,'0')+'-1111-4111-8111-111111111111';
const sha='a'.repeat(40),voice='b'.repeat(64),digest=s=>createHash('sha256').update(s,'utf8').digest('hex');
function props(){
 const graph={version:id(1),parentVersion:id(2),shot:id(3),voiceSha256:voice,frames:40,cueIds:['beat-1','beat-2'],nodes:[
  {id:'card',kind:'container',properties:{x:200,y:300,text:'Request'}},
  {id:'db',kind:'container',properties:{x:1200,y:300,text:'Database'}},
  {id:'request',kind:'connector',properties:{from:'card',to:'db',packet:'request'}},
  {id:'move',kind:'animation',properties:{target:'card',property:'x',cue:'beat-1',keyframes:[{frame:3,value:200},{frame:19,value:300}]}}
 ]};
 const verifiedCues=[{beatId:'beat-1',anchor:'first',startFrame:3,endFrame:20},{beatId:'beat-2',anchor:'second',startFrame:20,endFrame:40}];
 const universalGraphJson=JSON.stringify(graph),universalTimingJson=JSON.stringify(verifiedCues);
 return {episodeKey:'EP009',shotKey:'SHOT01',workspaceShotKey:'SHOT 01',durationInFrames:40,voiceTakeId:id(4),audioSha256:voice,expectedSourceCommit:sha,verifiedCues,
  nativeBeats:verifiedCues.map(c=>({anchor:c.anchor,objects:[{shape:'box',x:0,y:0,z:0,color:'#112233'}]})),
  universalVersionId:id(1),universalStreamId:id(3),universalReviewRunId:id(5),universalGraphJson,universalGraphSha256:digest(universalGraphJson),
  universalTimingJson,universalTimingSha256:digest(universalTimingJson),universalCpuApproved:true};
}
const job=p=>({compositionId:'AT-FACTORY-REVISION-SHOT',width:1920,height:1080,fps:30,durationInFrames:40,inputProps:p});
test('reviewed graph flows through exact existing revision worker contract',()=>{
 const p=props();assert.ok(hasUniversalRender(p));assert.ok(validateRevisionRenderJob(job(p),sha));
 assert.deepEqual(decodeUniversalRender(p).cues,[{id:'beat-1',startFrame:3,endFrame:19},{id:'beat-2',startFrame:20,endFrame:39}]);
});
test('reject identity, source, permission, scope, digest and cue tampering',()=>{
 for(const patch of [{universalCpuApproved:false},{universalVersionId:id(8)},{universalReviewRunId:null},{universalStreamId:id(8)},{universalGraphSha256:'c'.repeat(64)},{universalTimingSha256:'c'.repeat(64)},{episodeKey:'EP007'},{workspaceShotKey:'SHOT 02'},{packageSceneRevision:true},{sourceRevisionId:id(9)},{universalExtra:true}]){
  assert.throws(()=>validateRevisionRenderJob(job({...props(),...patch}),sha));
 }
 const p=props();delete p.universalGraphJson;assert.throws(()=>validateRevisionRenderJob(job(p),sha));
 assert.throws(()=>validateRevisionRenderJob(job(props()),'d'.repeat(40)));
});
test('reject unapproved assets, unsupported properties, wrong timing and excessive composed transforms',()=>{
 for(const mutate of [
  g=>g.nodes.push({id:'asset',kind:'asset',asset:{id:'database@1',blobSha:'a'.repeat(40)},properties:{}}),
  g=>g.nodes[0].properties.roughness=.5,
  g=>g.nodes[3].properties.keyframes[1].frame=20,
  g=>{g.nodes.push({id:'group',kind:'group',properties:{scale:20}});g.nodes[0].parent='group';g.nodes[0].properties.scale=20;},
  g=>g.nodes=[]
 ]){
  const p=props(),g=JSON.parse(p.universalGraphJson);mutate(g);p.universalGraphJson=JSON.stringify(g);p.universalGraphSha256=digest(p.universalGraphJson);
  assert.throws(()=>validateRevisionRenderJob(job(p),sha));
 }
});
test('legacy job remains unchanged, partial graph marker cannot fall back',()=>{
 const p=props();for(const k of Object.keys(p))if(k.startsWith('universal'))delete p[k];
 assert.equal(hasUniversalRender(p),false);assert.ok(validateRevisionRenderJob(job(p),sha));
 assert.throws(()=>validateRevisionRenderJob(job({...p,universalVersionId:id(1)}),sha));
});

test('locked legacy asset uses exact source identity and supported properties only',()=>{
 const p=props(),g=JSON.parse(p.universalGraphJson);
 const asset={id:'pill',kind:'asset',asset:{id:'ATSemanticPill@legacy-v1',blobSha:'f815c849d1b77c7cbe609f74a15b8104e88a2ffe'},properties:{x:600,y:300,label:'Active',activity:.6}};
 g.nodes.push(asset);
 const run=()=>{p.universalGraphJson=JSON.stringify(g);p.universalGraphSha256=digest(p.universalGraphJson);return validateRevisionRenderJob(job(p),sha);};
 assert.ok(run());
 for(const patch of [{label:'Excessively long label'},{activity:1.1},{color:'#ff0000'},{rotationX:.5}]){
  const original=asset.properties;asset.properties={...original,...patch};assert.throws(run);asset.properties=original;
 }
 asset.asset.blobSha='c'.repeat(40);assert.throws(run);
 asset.asset={id:'ep003-user-database@source-v1',blobSha:'a599dccc2a46a155db2bd839d86b1dac9444fdb4'};assert.throws(run);
});

test('historical primary node renders with exact pinned source and bounded labels',()=>{
 const p=props(),g=JSON.parse(p.universalGraphJson);
 const asset={id:'server',kind:'asset',asset:{id:'ATPrimaryNode@legacy-v1',blobSha:'54203dca0680da3f80ccb10e9cf3868378192778'},properties:{x:600,y:300,label:'Application server',width:400,height:330,activity:.5}};
 g.nodes.push(asset);
 const run=()=>{p.universalGraphJson=JSON.stringify(g);p.universalGraphSha256=digest(p.universalGraphJson);return validateRevisionRenderJob(job(p),sha);};
 assert.ok(run());asset.properties.label='This label is definitely too long';assert.throws(run);
 asset.properties.label='Application server';asset.asset.blobSha='c'.repeat(40);assert.throws(run);
});

test('explicitly approved seven native profiles enter the same reviewed Worker contract',()=>{
 const pins=[['ep003-user-database@source-v1','a599dccc2a46a155db2bd839d86b1dac9444fdb4'],['enterprise-server@4','9ecc88a98954d9442e7cba3fcac25bb71624ec92'],['network-gateway@4','9ecc88a98954d9442e7cba3fcac25bb71624ec92'],['database@1','9ecc88a98954d9442e7cba3fcac25bb71624ec92'],['payment-card@1','9ecc88a98954d9442e7cba3fcac25bb71624ec92'],['payment-terminal@1','9ecc88a98954d9442e7cba3fcac25bb71624ec92'],['credential-vault@1','9ecc88a98954d9442e7cba3fcac25bb71624ec92']];
 for(const [assetId,blobSha] of pins){
  const p=props(),g=JSON.parse(p.universalGraphJson);
  const a={id:'premium',kind:'asset',asset:{id:assetId,blobSha},properties:{x:700,y:600,scale:1.2}};
  g.nodes.push(a);
  const run=()=>{p.universalGraphJson=JSON.stringify(g);p.universalGraphSha256=digest(p.universalGraphJson);return validateRevisionRenderJob(job(p),sha);};
  assert.ok(run());a.properties.metalness=.5;assert.throws(run);delete a.properties.metalness;
  a.asset.blobSha='c'.repeat(40);assert.throws(run);
 }
});
test('native constraints refuse portless connectors, non-native opacity and unsafe z tracks',()=>{
 const p=props(),g=JSON.parse(p.universalGraphJson);
 const card={id:'premium',kind:'asset',asset:{id:'payment-card@1',blobSha:'9ecc88a98954d9442e7cba3fcac25bb71624ec92'},properties:{x:700,y:600}};
 g.nodes.push(card);
 const run=()=>{p.universalGraphJson=JSON.stringify(g);p.universalGraphSha256=digest(p.universalGraphJson);return validateRevisionRenderJob(job(p),sha);};
 assert.ok(run());g.nodes[2].properties.to='premium';assert.throws(run);g.nodes[2].properties.to='db';
 card.properties.opacity=.5;assert.throws(run);delete card.properties.opacity;
 card.properties.z=1001;assert.throws(run);delete card.properties.z;
 g.nodes.push({id:'depth',kind:'animation',properties:{target:'premium',property:'z',keyframes:[{frame:0,value:0},{frame:20,value:1001}]}});
 assert.throws(run);
});
