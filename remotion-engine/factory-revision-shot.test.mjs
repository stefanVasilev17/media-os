import {strict as assert} from 'node:assert';
import {createHash} from 'node:crypto';
import {test} from 'node:test';
import {FACTORY_REVISION_SHOT,revisionBeatAtFrame,revisionTimeline} from './src/factory/revision-shot-contract.mjs';
import {verifyRevisionVoiceBytes,verifyRevisionVoiceProbe} from './factory-revision-audio.mjs';
import {validateRevisionRenderJob} from './revision-worker-preflight.mjs';

const box={shape:'box',x:1,y:2,z:3,color:'#27dce7'};
const sphere={shape:'sphere',x:-2,y:0,z:0,color:'#ffd078'};
const props={episodeKey:'EP009',shotKey:'SHOT99',durationInFrames:48,verifiedCues:[
  {beatId:'b',anchor:'storage',startFrame:25,endFrame:35},
  {beatId:'a',anchor:'request',startFrame:5,endFrame:20},
],nativeBeats:[{anchor:'storage',objects:[sphere]},{anchor:'request',objects:[box]}]};

test('revision objects appear at their matched cues and hold through spoken pauses',()=>{
  const timeline=revisionTimeline(props);
  assert.deepEqual(timeline.map(({startFrame,endFrame})=>[startFrame,endFrame]),[[5,20],[25,35]]);
  assert.equal(revisionBeatAtFrame(timeline,4),null);
  assert.equal(revisionBeatAtFrame(timeline,5).beat.objects[0],box);
  assert.equal(revisionBeatAtFrame(timeline,24).beat.objects[0],box);
  assert.equal(revisionBeatAtFrame(timeline,25).beat.objects[0],sphere);
  assert.equal(revisionBeatAtFrame(timeline,47).scale,1);
  assert.equal(revisionBeatAtFrame(timeline,25).scale,0.83);
});

test('rejects protected episodes, missing or ambiguous cues, and invalid geometry',()=>{
  assert.doesNotThrow(()=>revisionTimeline({...props,episodeKey:'EP999',shotKey:'SHOT01'}));
  for (const episodeKey of ['EP008','EP0072','EP1000'])
    assert.throws(()=>revisionTimeline({...props,episodeKey}),/EPISODE_OR_SHOT_INVALID/);
  assert.throws(()=>revisionTimeline({...props,shotKey:'SHOT00'}),/EPISODE_OR_SHOT_INVALID/);
  assert.throws(()=>revisionTimeline({...props,verifiedCues:props.verifiedCues.slice(1)}),/MISSING_VERIFIED_CUE/);
  assert.throws(()=>revisionTimeline({...props,verifiedCues:[...props.verifiedCues,props.verifiedCues[0]]}),/AMBIGUOUS/);
  assert.throws(()=>revisionTimeline({...props,durationInFrames:10}),/CUE_INVALID/);
  assert.throws(()=>revisionTimeline({...props,nativeBeats:[{anchor:'request',objects:[{...box,x:Infinity}]}]}),/OBJECT_INVALID/);
});

test('revision voice must match the pinned bytes and be linear PCM WAV of the declared length',()=>{
  const audio=Buffer.alloc(100);
  audio.write('RIFF',0); audio.write('WAVE',8);
  const sha=createHash('sha256').update(audio).digest('hex');
  verifyRevisionVoiceBytes('audio/wav; charset=binary',audio,sha);
  assert.throws(()=>verifyRevisionVoiceBytes('audio/wav',audio,'0'.repeat(64)),/SHA256_MISMATCH/);
  assert.throws(()=>verifyRevisionVoiceBytes('audio/wav',audio,undefined),/SHA256_REQUIRED/);
  assert.throws(()=>verifyRevisionVoiceBytes('audio/mpeg',audio,sha),/MUST_BE_PCM_WAV/);
  assert.throws(()=>verifyRevisionVoiceBytes('audio/wav',Buffer.alloc(100),sha),/MUST_BE_PCM_WAV/);
  const probe={format:{format_name:'wav'},streams:[{codec_type:'audio',codec_name:'pcm_s16le',duration:'1.58'}]};
  verifyRevisionVoiceProbe(probe,48);
  for (const codec_name of ['mp3','adpcm_ima_wav','pcm_mulaw'])
    assert.throws(()=>verifyRevisionVoiceProbe({...probe,streams:[{...probe.streams[0],codec_name}]},48),/MUST_BE_PCM_WAV/);
  assert.throws(()=>verifyRevisionVoiceProbe(probe,60),/DURATION_MISMATCH/);
});

test('revision worker preflight preserves source attestation and output format',()=>{
  const sha='a'.repeat(40);
  const job={compositionId:FACTORY_REVISION_SHOT,width:1920,height:1080,fps:30,durationInFrames:48,
    inputProps:{...props,expectedSourceCommit:sha}};
  assert.ok(validateRevisionRenderJob(job,sha));
  assert.throws(()=>validateRevisionRenderJob(job,'b'.repeat(40)),/WORKER_SHA_NOT_PINNED/);
  assert.throws(()=>validateRevisionRenderJob({...job,width:1280},sha),/REQUIRES_1920X1080_30FPS/);
  assert.throws(()=>validateRevisionRenderJob({...job,durationInFrames:49},sha),/FRAME_MISMATCH/);
});
