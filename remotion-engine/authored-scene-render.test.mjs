import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {validateRevisionRenderJob} from './revision-worker-preflight.mjs';
import {verifyAuthoredScene} from './universal-scene-render-contract.mjs';

// Synthetic IDs only. Database admission is covered by PackageSceneMigrationPostgresTest.
const uid=n=>String(n).padStart(8,'0')+'-1111-4111-8111-111111111111';
const commit='c'.repeat(40);
const keys=()=>['EP100-SHOT01','EP100-SHOT02'];
function props(shot=2){
 const first=shot===1,offset=first?0:54;
 return {packageFirstPass:true,authoredScene:true,packageId:uid(1),episodeKey:'EP100',shotKey:'SHOT0'+shot,workspaceShotKey:'SHOT 0'+shot,
  sourceSha256:'d'.repeat(64),narrationSha256:'e'.repeat(64),scriptRevision:1,voiceBytes:1024,voiceTakeId:uid(2),audioSha256:'b'.repeat(64),
  audioFrames:150,audioOffsetFrames:offset,durationInFrames:150+offset,expectedSourceCommit:commit,maximumFrames:300,
  directorCpuApproved:true,previewOnly:false,nativeBeats:[],
  verifiedCues:[{beatId:'beat-1',anchor:'one',startFrame:offset+5,endFrame:offset+80},{beatId:'beat-2',anchor:'two',startFrame:offset+80,endFrame:150+offset}],
  ...(first?{}:{previousRenderId:uid(3),previousVideoSha256:'f'.repeat(64),previousVideoBytes:2048,previousFrameCount:150,previousLastEncodedFrame:149})};
}
const job=p=>({compositionId:'AT-FACTORY-REVISION-SHOT',width:1920,height:1080,fps:30,durationInFrames:p.durationInFrames,inputProps:p});
const run=p=>validateRevisionRenderJob(job(p),commit,keys);

test('any episode and SHOT with a compiled hand-written scene is accepted',()=>{
 assert.equal(run(props(1)),true);assert.equal(run(props(2)),true);
 assert.equal(verifyAuthoredScene({...props(2),previousLastFrameDataUri:'data:image/png;base64,x'},keys()),'EP100-SHOT02');
});
test('fails before CPU on missing scene, voice, cue, predecessor, commit or CPU bound',()=>{
 for(const [name,mutate] of Object.entries({
  'scene not compiled':p=>p.episodeKey='EP101','falsy marker':p=>p.authoredScene=false,'first pass marker':p=>delete p.packageFirstPass,
  'graph mixed in':p=>p.universalGraphJson='{}','voice sha':p=>p.audioSha256='x','no cues':p=>p.verifiedCues=[],
  'cue gap':p=>p.verifiedCues[1].startFrame++,'cue before voice':p=>p.verifiedCues[0].startFrame=10,'cue order':p=>p.verifiedCues[0].beatId='beat-2',
  'short last cue':p=>p.verifiedCues[1].endFrame--,'wrong offset':p=>p.audioOffsetFrames=0,'no predecessor':p=>delete p.previousRenderId,
  'wrong last frame':p=>p.previousLastEncodedFrame=148,'injected image':p=>p.previousLastFrameDataUri='data:image/png;base64,x',
  'other commit':p=>p.expectedSourceCommit='a'.repeat(40),'cpu bound':p=>p.maximumFrames=100,'no approval':p=>p.directorCpuApproved=false})){
  const p=props(2);mutate(p);assert.throws(()=>run(p),undefined,name);
 }
});
test('worker keeps exact voice and predecessor checks before CPU and seam check after it',()=>{
 const worker=readFileSync(new URL('./cpu-worker.mjs',import.meta.url),'utf8');
 const flow=worker.slice(worker.indexOf('async function render(job)'));
 const at=text=>{const i=flow.indexOf(text);assert.ok(i>0,text);return i;};
 assert.ok(at('await prepareRevisionVoice(')<at('await renderMedia('));
 assert.ok(at('await prepareFirstPassPredecessor(')<at('await renderMedia('));
 assert.ok(at('await renderMedia(')<at('if(firstPassLast)await verifyShot12EncodedSeam('));
});

test('the live worker and its helpers avoid the vsync option removed from current ffmpeg',()=>{
 const worker=readFileSync(new URL('./cpu-worker.mjs',import.meta.url),'utf8');
 const helpers=[...worker.matchAll(/from '(\.\/[^']+\.mjs)'/g)].map(m=>m[1]);
 assert.ok(helpers.includes('./ep005-shot12-predecessor.mjs'));
 for(const file of ['./cpu-worker.mjs',...helpers])
  assert.doesNotMatch(readFileSync(new URL(file,import.meta.url),'utf8'),/['"]-vsync['"]/,file);
});
