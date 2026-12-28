import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {validateUniversalGraph,parseUniversalGraph} from './universal-scene-graph.mjs';
import {projectUniversalFrame} from './universal-scene-projection.mjs';
import {approvedAsset,approvedNativeProfiles,approvedFlatProfiles,EP003_DATABASE} from './universal-scene-assets.mjs';
import {decodeUniversalRender} from './universal-scene-render-contract.mjs';
import {validateRevisionRenderJob} from './revision-worker-preflight.mjs';
import {createHash} from 'node:crypto';

const draft=JSON.parse(readFileSync(new URL('./fixtures/ep0072-shot05-first-pass.json',import.meta.url),'utf8'));
// Synthetic IDs ONLY for renderer unit tests. Do not copy these to production receipts.
const uid=n=>String(n).padStart(8,'0')+'-1111-4111-8111-111111111111';
const graph=()=>({version:uid(2),parentVersion:uid(1),shot:uid(3),voiceSha256:draft.voiceSha256,
 frames:draft.durationInFrames,cueIds:draft.sourceCues.map(c=>c.beatId),nodes:draft.edits.map(e=>structuredClone(e.node))});
const cues=draft.sourceCues.map(c=>({id:c.beatId,startFrame:c.startFrame,endFrame:c.endFrame-1}));
const project=(g,f)=>projectUniversalFrame(g,f,cues,EP003_DATABASE.id,EP003_DATABASE.blobSha,approvedNativeProfiles,approvedFlatProfiles);
const visible=(f,id)=>project(graph(),f).visual.some(v=>v.id===id&&v.opacity>0);

test('draft preserves exact approved input and measured cue mapping, not fabricated production identity',()=>{
 assert.equal(draft.status,'UNREVIEWED_DRAFT_NOT_ADMITTED');
 assert.equal(draft.voiceTakeId,'0a9333a1-f9d1-4a63-995f-2d9f9dbde098');
 assert.equal(draft.voiceSha256,'dbe32fab1ca3b346378a750e004fc87ea81b66735c533a4f8231764b2b2f17ca');
 assert.equal(draft.predecessor.renderId,'0eb7a1b6-994c-47f7-93b3-3ab6d6dcbd10');
 assert.equal(draft.predecessor.lastEncodedFrame,draft.predecessor.frames-1);
 assert.equal(draft.audioFrames,864);assert.equal(draft.durationInFrames,918);
 assert.deepEqual(draft.sourceCues.map(c=>c.startFrame),[98,199,359,455,822]);
 assert.deepEqual(draft.sourceCues.map(c=>c.endFrame),[199,359,455,822,918]);
 assert.ok(draft.edits.length<=64&&draft.edits.every(e=>e.operation==='add'&&e.target===e.node.id));
 assert.ok(!('streamId' in draft)&&!('reviewRunId' in draft)&&!('version' in draft));
});
test('existing native graph parser and projection accept every draft frame',()=>{
 const g=parseUniversalGraph(JSON.stringify(graph()),approvedAsset);
 for(let f=0;f<g.frames;f++){
  const p=project(g,f);
  assert.ok(p.visual.every(v=>Number.isFinite(v.opacity)&&v.matrix.every(Number.isFinite)));
  assert.ok(p.native3d.every(v=>v.position.every(Number.isFinite)&&Number.isFinite(v.scale)));
 }
});
test('five beats reveal in order and original approved asset pin is retained',()=>{
 assert.equal(visible(97,'prime-17-value'),false);
 assert.equal(visible(115,'prime-17-value'),true);
 assert.equal(visible(198,'toy-product-value'),false);
 assert.equal(visible(199,'toy-product-value'),true);
 assert.equal(visible(358,'rsa-label'),false);
 assert.equal(visible(380,'rsa-label'),true);
 assert.equal(visible(454,'digit-scale'),false);
 assert.equal(visible(455,'digit-scale'),true);
 assert.equal(project(graph(),821).native3d.length,0);
 assert.equal(project(graph(),847).native3d[0].assetId,'credential-vault@1');
 assert.equal(visible(917,'factoring-dependency'),true);
});
test('tampered asset and out-of-range keyframes fail the existing renderer validators',()=>{
 let g=graph();g.nodes.find(n=>n.id==='private-key').asset.blobSha='a'.repeat(40);
 assert.throws(()=>validateUniversalGraph(g,approvedAsset));
 g=graph();g.nodes.find(n=>n.id==='key-reveal').properties.keyframes[0].frame=821;
 assert.throws(()=>project(g,822));
});
test('draft cannot bypass existing native render admission for imported EP0072',()=>{
 const g=graph(),verifiedCues=draft.sourceCues.map(({beatId,anchor,startFrame,endFrame})=>({beatId,anchor,startFrame,endFrame}));
 assert.throws(()=>decodeUniversalRender({episodeKey:'EP0072',shotKey:'SHOT05',workspaceShotKey:'SHOT 05',durationInFrames:g.frames,
  voiceTakeId:draft.voiceTakeId,audioSha256:g.voiceSha256,verifiedCues,
  universalVersionId:g.version,universalStreamId:g.shot,universalReviewRunId:uid(4),universalGraphJson:JSON.stringify(g),
  universalGraphSha256:'a'.repeat(64),universalTimingJson:JSON.stringify(verifiedCues),universalTimingSha256:'b'.repeat(64),universalCpuApproved:true}),
 /UNIVERSAL_REVIEWED_RENDER_CONTRACT_INVALID/);
});

// Synthetic reviewed identities exercise the render contract, never database admission.
const sourceCommit='c'.repeat(40);
function reviewedPackageProps(first=false){
 const g=graph(),verifiedCues=draft.sourceCues.map(({beatId,anchor,startFrame,endFrame})=>({beatId,anchor,startFrame,endFrame}));
 const props={packageFirstPass:true,packageId:uid(8),episodeKey:first?'EP100':'EP0072',shotKey:first?'SHOT01':'SHOT05',workspaceShotKey:first?'SHOT 01':'SHOT 05',
 sourceSha256:'d'.repeat(64),narrationSha256:'e'.repeat(64),scriptRevision:1,voiceBytes:461887,
 voiceTakeId:uid(7),audioSha256:g.voiceSha256,durationInFrames:g.frames,audioFrames:first?918:864,audioOffsetFrames:first?0:54,
 expectedSourceCommit:sourceCommit,maximumFrames:g.frames,directorCpuApproved:true,previewOnly:false,nativeBeats:[],verifiedCues,
 universalVersionId:g.version,universalStreamId:g.shot,universalReviewRunId:uid(4),universalGraphJson:JSON.stringify(g),
 universalTimingJson:JSON.stringify(verifiedCues),universalCpuApproved:true};
 const digest=raw=>createHash('sha256').update(raw,'utf8').digest('hex');
 props.universalGraphSha256=digest(props.universalGraphJson);props.universalTimingSha256=digest(props.universalTimingJson);
 if(!first)Object.assign(props,{previousRenderId:uid(6),previousVideoSha256:'f'.repeat(64),previousVideoBytes:3836303,previousFrameCount:1593,previousLastEncodedFrame:1592});
 return props;
}
const job=props=>({compositionId:'AT-FACTORY-REVISION-SHOT',width:1920,height:1080,fps:30,durationInFrames:props.durationInFrames,inputProps:props});
test('explicit generic package contract accepts independent synthetic package identities and successor seam',()=>{
 for(const first of [false,true]){const props=reviewedPackageProps(first);assert.equal(decodeUniversalRender(props).graph.frames,918);assert.equal(validateRevisionRenderJob(job(props),sourceCommit),true);}
});
test('first-pass worker rejects missing review, wrong predecessor, wrong audio offset, injected image and graph digest',()=>{
 for(const mutate of [p=>delete p.universalReviewRunId,p=>p.previousLastEncodedFrame--,p=>p.audioOffsetFrames=0,p=>p.previousLastFrameDataUri='data:image/png;base64,abc',p=>p.universalGraphSha256='0'.repeat(64),p=>delete p.packageFirstPass,p=>p.previewOnly=true,p=>p.nativeBeats=[{}],p=>p.maximumFrames=917]){
  const props=reviewedPackageProps();mutate(props);assert.throws(()=>validateRevisionRenderJob(job(props),sourceCommit));
 }
});
