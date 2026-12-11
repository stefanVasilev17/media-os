import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {createHash} from 'node:crypto';
import {validateScenePlanJob,readScenePlanVoice,verifyScenePlanAudioProbe,verifyScenePlanOutputProbe,scenePlanCompletionEvidence,scenePlanCompletionHeader,SCENE_PLAN_COMPOSITION} from '../../scene-plan-execution.mjs';
const sha=x=>createHash('sha256').update(x).digest('hex');
const commit='a'.repeat(40),id='00000000-0000-4000-8000-000000000001';
const audio=Buffer.alloc(1024,23);
const fixture=JSON.parse(fs.readFileSync(new URL('./java-preview.json',import.meta.url),'utf8'));
const planJson=JSON.stringify(fixture.result.plan);
const build=()=>({renderId:id,episodeId:null,compositionId:SCENE_PLAN_COMPOSITION,profile:'REVIEW',width:1920,height:1080,fps:30,durationInFrames:90,inputProps:{scope:'ADMITTED_SCENE_PLAN_V1',packageId:id,renderRequestId:id,auditId:id,episodeKey:'EP008',shotKey:'SHOT01',expectedSourceCommit:commit,referenceCommit:fixture.referenceCommit,previewOnly:false,directorCpuApproved:true,prototypeBytesVerified:true,voiceTakeId:id,scriptRevision:1,audioBytes:audio.length,measuredSeconds:'3.000',durationInFrames:90,maximumFrames:90,sourceSha256:fixture.sourceSha256,previewSha256:fixture.result.previewSha256,scenePlanJson:planJson,scenePlanSha256:sha(planJson),catalogSha256:'c'.repeat(64),referenceDependencySha256:'d'.repeat(64),narrationSha256:'e'.repeat(64),audioSha256:sha(audio),alignmentMetadataSha256:'f'.repeat(64),candidatePrototypeSha256s:['1'.repeat(64),'2'.repeat(64),'3'.repeat(64)],selectedPrototypeSha256:'2'.repeat(64)}});
// These synthetic test values never become an admission or a real episode approval.
test('valid admitted wire contract',()=>assert.equal(validateScenePlanJob(build(),commit,SCENE_PLAN_COMPOSITION).seconds,3));
const cases=[['old EP',j=>j.inputProps.episodeKey='EP007'],['synthetic EP',j=>j.inputProps.episodeKey='EP900'],['noncanonical EP',j=>j.inputProps.episodeKey='EP0008'],['continuity',j=>j.inputProps.shotKey='SHOT02'],['wrong source',j=>j.inputProps.expectedSourceCommit='b'.repeat(40)],['preview',j=>j.inputProps.previewOnly=true],['CPU consent',j=>j.inputProps.directorCpuApproved=false],['prototype proof',j=>j.inputProps.prototypeBytesVerified=false],['bad profile',j=>j.profile='FAST_PREVIEW'],['wrong frames',j=>j.durationInFrames=91],['bad cap',j=>j.inputProps.maximumFrames=89],['stale plan bytes',j=>j.inputProps.scenePlanJson+=' '],['wrong take',j=>j.inputProps.voiceTakeId='not a UUID'],['wrong clock',j=>j.inputProps.measuredSeconds='2.000'],['invalid audio bytes',j=>j.inputProps.audioBytes=25*1024*1024],['prototype mismatch',j=>j.inputProps.selectedPrototypeSha256='4'.repeat(64)],['duplicate prototypes',j=>j.inputProps.candidatePrototypeSha256s.fill('2'.repeat(64))],['reference mismatch',j=>j.inputProps.referenceCommit='b'.repeat(40)],['missing audit',j=>delete j.inputProps.auditId],['wrong blob',j=>{const p=JSON.parse(j.inputProps.scenePlanJson);p.nodes[0].blob='0'.repeat(40);j.inputProps.scenePlanJson=JSON.stringify(p);j.inputProps.scenePlanSha256=sha(j.inputProps.scenePlanJson); }]];
for(const [name,mutate] of cases)test('reject '+name,()=>{const j=build();mutate(j);assert.throws(()=>validateScenePlanJob(j,commit,SCENE_PLAN_COMPOSITION));});
test('generic worker cannot claim',()=>assert.throws(()=>validateScenePlanJob(build(),commit,'')));
test('audio bytes and digest match',async()=>assert.deepEqual(await readScenePlanVoice(new Response(audio),build().inputProps),audio));
test('wrong audio bytes rejected',async()=>assert.rejects(readScenePlanVoice(new Response(Buffer.alloc(1024,42)),build().inputProps)));
test('oversize stream rejected',async()=>assert.rejects(readScenePlanVoice(new Response(Buffer.alloc(1025,23)),build().inputProps)));
test('wrong content length rejected',async()=>assert.rejects(readScenePlanVoice(new Response(audio,{headers:{'content-length':'12'}}),build().inputProps)));
test('non-success audio response rejected',async()=>assert.rejects(readScenePlanVoice(new Response(audio,{status:409}),build().inputProps)));
test('voice probe',()=>assert.doesNotThrow(()=>verifyScenePlanAudioProbe({streams:[{codec_type:'audio',duration:'3.0'}]},3)));
test('voice duration drift',()=>assert.throws(()=>verifyScenePlanAudioProbe({streams:[{codec_type:'audio',duration:'3.3'}]},3)));
const output=()=>({streams:[{codec_type:'video',codec_name:'h264',width:1920,height:1080,r_frame_rate:'30/1',nb_read_frames:'90',duration:'3.0',start_time:'0.0'},{codec_type:'audio',codec_name:'aac',sample_rate:'48000',duration:'3.0',start_time:'0.0'}]});
test('output exact clock',()=>assert.doesNotThrow(()=>verifyScenePlanOutputProbe(output(),90,3)));
test('lost video frame',()=>{let p=output();p.streams[0].nb_read_frames='89';assert.throws(()=>verifyScenePlanOutputProbe(p,90,3));});
test('truncated audio',()=>{let p=output();p.streams[1].duration='2.7';assert.throws(()=>verifyScenePlanOutputProbe(p,90,3));});

const syntheticVideo=Buffer.alloc(1024,7);
test('native evidence binds admitted row and exact output hash',()=>{
  const j=build();const r=scenePlanCompletionEvidence(j,output(),syntheticVideo,3);
  assert.equal(r.planWireSha256,j.inputProps.scenePlanSha256);assert.equal(r.audioSha256,j.inputProps.audioSha256);
  assert.equal(r.videoSha256,sha(syntheticVideo));assert.equal(r.frames,90);
  assert.deepEqual(JSON.parse(Buffer.from(scenePlanCompletionHeader(r,syntheticVideo),'base64url').toString('utf8')),r);
});
test('completion rejects changed output bytes',()=>{
  const r=scenePlanCompletionEvidence(build(),output(),syntheticVideo,3);
  assert.throws(()=>scenePlanCompletionHeader(r,Buffer.alloc(1024,8)));
});
test('completion rejects output without valid native probe',()=>{
  const p=output();p.streams[0].nb_read_frames='89';assert.throws(()=>scenePlanCompletionEvidence(build(),p,syntheticVideo,3));
});
test('completion rejects truncated or missing evidence',()=>{
  assert.throws(()=>scenePlanCompletionEvidence(build(),output(),Buffer.alloc(100),3));
  assert.throws(()=>scenePlanCompletionHeader(null,syntheticVideo));
});

test('current visual revision wire digest accepted',()=>{const j=build();j.inputProps.visualRevisionSha256='a'.repeat(64);assert.equal(validateScenePlanJob(j,commit,SCENE_PLAN_COMPOSITION).props.visualRevisionSha256,'a'.repeat(64));});
for(const value of [null,'old-revision','A'.repeat(64)])test('malformed visual revision wire digest rejected '+String(value),()=>{const j=build();j.inputProps.visualRevisionSha256=value;assert.throws(()=>validateScenePlanJob(j,commit,SCENE_PLAN_COMPOSITION));});
